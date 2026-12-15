package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import org.ppsspp.ppsspp.duo.DuoModContext;
import org.ppsspp.ppsspp.duo.DuoStatus;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Locale;

// The hotwiring mini-game's bottom-screen art for GTA: Chinatown Wars (PSP), read from the player's
// own disc. The PSP version still carries the DS backgrounds in ROM.WAD, so nothing ships with the app.
//
// ROM.TOC: 12-byte records (u32 name hash, u32 offset, u32 size), sorted by hash. The hash is Jenkins
// one-at-a-time over the upper-case name. A background is a DS tile map: <name>_screen.bin is u16 width
// and height in tiles, then u16 entries (tile:10, hflip:1, vflip:1, palette:4); <name>_tiles.bin holds
// 8x8 tiles, 8bpp when it has 64 bytes for every tile the map uses, else 4bpp; the palette is BGR555
// and index 0 is transparent.
final class CtwHotwireArt {
	interface Listener {
		// On the UI thread, possibly before load() returns (cached art). art is null if the disc
		// couldn't be read.
		void onArt(CtwHotwireArt art);
	}

	interface FileListener {
		// On the UI thread. data is null if the file isn't on the disc or couldn't be read.
		void onFile(byte[] data);
	}

	static final int EASY = 0, MEDIUM = 1, HARD = 2, BLUESCREEN = 3;
	static final int WIDTH = 256, HEIGHT = 192;

	private static final String TAG = "PPSSPPDuo";
	private static final String TOC_PATH = "disc0:/PSP_GAME/USRDIR/WAD/ROM.TOC";
	private static final String WAD_PATH = "disc0:/PSP_GAME/USRDIR/WAD/ROM.WAD";
	private static final String[] TIER_NAMES = {"hw_easy", "hw_medium", "hw_hard", "hw_bluescreen"};
	private static final String PALETTE = "mini_BottomScreenPalette.pal";
	private static final int MAX_READ = 1024 * 1024;
	// Bump when the cached pictures change.
	private static final int CACHE_VERSION = 1;

	// The last TOC read, reused by readFile().
	private static String tocKey;
	private static byte[] tocData;

	private final Bitmap[] backgrounds = new Bitmap[TIER_NAMES.length];

	private CtwHotwireArt() {}

	// 256x192, or null if this tier's files aren't on the disc.
	Bitmap background(int tier) {
		return tier >= 0 && tier < backgrounds.length ? backgrounds[tier] : null;
	}

	static void load(DuoModContext host, Listener listener) {
		DuoStatus s = host.getStatus();
		File dir = new File(host.getContext().getFilesDir(), "duo/ctw/" + s.gameId + "_" + s.discVersion + "_" + CACHE_VERSION);
		CtwHotwireArt cached = fromCache(dir);
		if (cached != null) {
			listener.onArt(cached);
			return;
		}
		withToc(host, toc -> {
			if (toc == null) {
				Log.w(TAG, "CTW: couldn't read ROM.TOC");
				listener.onArt(null);
				return;
			}
			new Loader(host, toc, dir, listener).step();
		});
	}

	// Reads one file of ROM.WAD by name, e.g. "mini_BottomScreenPaletteSprite.pal".
	static void readFile(DuoModContext host, String name, FileListener listener) {
		withToc(host, toc -> {
			long[] entry = toc != null ? findInToc(toc, hash(name)) : null;
			if (entry == null) {
				listener.onFile(null);
				return;
			}
			readRange(host, WAD_PATH, entry[0], (int)entry[1], listener);
		});
	}

	// Jenkins one-at-a-time over the upper-case name, as the game hashes its file names.
	static int hash(String name) {
		String upper = name.toUpperCase(Locale.ROOT);
		int h = 0;
		for (int i = 0; i < upper.length(); i++) {
			h += upper.charAt(i) & 0xff;
			h += h << 10;
			h ^= h >>> 6;
		}
		h += h << 3;
		h ^= h >>> 11;
		h += h << 15;
		return h;
	}

	// {offset, size} of the file with this hash, or null.
	static long[] findInToc(byte[] toc, int hash) {
		int lo = 0;
		int hi = toc.length / 12 - 1;
		while (lo <= hi) {
			int mid = (lo + hi) >>> 1;
			int c = Integer.compareUnsigned(s32(toc, mid * 12), hash);
			if (c == 0) {
				return new long[] {s32(toc, mid * 12 + 4) & 0xffffffffL, s32(toc, mid * 12 + 8) & 0xffffffffL};
			}
			if (c < 0) {
				lo = mid + 1;
			} else {
				hi = mid - 1;
			}
		}
		return null;
	}

	// 256x192 ARGB pixels (the top of the map), or null if the files don't make sense.
	static int[] decodeBackground(byte[] screen, byte[] tiles, byte[] pal) {
		if (screen.length < 4) {
			return null;
		}
		int w = u16(screen, 0);
		int h = u16(screen, 2);
		int count = w * h;
		if (count == 0 || screen.length < 4 + 2 * count) {
			return null;
		}
		int colors = pal.length / 2;
		int[] argb = new int[colors];
		for (int i = 0; i < colors; i++) {
			int v = u16(pal, 2 * i);
			int r = (v & 31) * 255 / 31;
			int g = ((v >> 5) & 31) * 255 / 31;
			int b = ((v >> 10) & 31) * 255 / 31;
			argb[i] = 0xFF000000 | r << 16 | g << 8 | b;
		}
		int maxTile = 0;
		for (int i = 0; i < count; i++) {
			maxTile = Math.max(maxTile, u16(screen, 4 + 2 * i) & 0x3ff);
		}
		boolean bpp8 = tiles.length >= (maxTile + 1) * 64 && colors > 16;
		int tileSize = bpp8 ? 64 : 32;
		int[] out = new int[WIDTH * HEIGHT];
		for (int i = 0; i < count; i++) {
			int e = u16(screen, 4 + 2 * i);
			int base = (e & 0x3ff) * tileSize;
			int tx = (i % w) * 8;
			int ty = (i / w) * 8;
			if (base + tileSize > tiles.length || tx >= WIDTH || ty >= HEIGHT) {
				continue;
			}
			boolean hflip = (e & 0x400) != 0;
			boolean vflip = (e & 0x800) != 0;
			int bank = (e >> 12) * 16;
			for (int y = 0; y < 8; y++) {
				int py = ty + (vflip ? 7 - y : y);
				if (py >= HEIGHT) {
					continue;
				}
				for (int x = 0; x < 8; x++) {
					int ci;
					if (bpp8) {
						ci = tiles[base + y * 8 + x] & 0xff;
					} else {
						int pair = tiles[base + y * 4 + (x >> 1)] & 0xff;
						ci = (x & 1) != 0 ? pair >> 4 : pair & 15;
						if (ci != 0) {
							ci += bank;
						}
					}
					if (ci == 0 || ci >= colors) {
						continue;
					}
					int px = tx + (hflip ? 7 - x : x);
					if (px < WIDTH) {
						out[py * WIDTH + px] = argb[ci];
					}
				}
			}
		}
		return out;
	}

	// Reads the palette, then each tier's map and tiles, one request after another.
	private static final class Loader {
		private final DuoModContext host;
		private final byte[] toc;
		private final File dir;
		private final Listener listener;
		private final String[] names = new String[1 + 2 * TIER_NAMES.length];
		private final byte[][] data = new byte[names.length][];
		private final boolean[] absent = new boolean[names.length];
		private boolean readFailed;
		private int next;

		Loader(DuoModContext host, byte[] toc, File dir, Listener listener) {
			this.host = host;
			this.toc = toc;
			this.dir = dir;
			this.listener = listener;
			names[0] = PALETTE;
			for (int t = 0; t < TIER_NAMES.length; t++) {
				names[1 + 2 * t] = TIER_NAMES[t] + "_screen.bin";
				names[2 + 2 * t] = TIER_NAMES[t] + "_tiles.bin";
			}
		}

		void step() {
			while (next < names.length) {
				int i = next++;
				long[] entry = findInToc(toc, hash(names[i]));
				if (entry == null) {
					absent[i] = true;
					continue;
				}
				readRange(host, WAD_PATH, entry[0], (int)entry[1], bytes -> {
					if (bytes == null) {
						readFailed = true;
					} else {
						data[i] = bytes;
					}
					step();
				});
				return;
			}
			finish();
		}

		private void finish() {
			CtwHotwireArt art = new CtwHotwireArt();
			boolean[] tierAbsent = new boolean[TIER_NAMES.length];
			int found = 0;
			for (int t = 0; t < TIER_NAMES.length; t++) {
				int s = 1 + 2 * t;
				tierAbsent[t] = absent[0] || absent[s] || absent[s + 1];
				if (data[0] == null || data[s] == null || data[s + 1] == null) {
					continue;
				}
				int[] pixels = decodeBackground(data[s], data[s + 1], data[0]);
				if (pixels != null) {
					art.backgrounds[t] = Bitmap.createBitmap(pixels, WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
					found++;
				}
			}
			Log.i(TAG, "CTW: " + found + " hotwiring backgrounds" + (readFailed ? " (read errors)" : ""));
			if (readFailed && found == 0) {
				listener.onArt(null);
				return;
			}
			if (!readFailed) {
				save(dir, art, tierAbsent);
			}
			listener.onArt(art);
		}
	}

	private static CtwHotwireArt fromCache(File dir) {
		CtwHotwireArt art = new CtwHotwireArt();
		for (int t = 0; t < TIER_NAMES.length; t++) {
			File png = new File(dir, TIER_NAMES[t] + ".png");
			if (png.isFile()) {
				Bitmap b = BitmapFactory.decodeFile(png.getPath());
				if (b == null) {
					return null;
				}
				art.backgrounds[t] = b;
			} else if (!new File(dir, TIER_NAMES[t] + ".none").isFile()) {
				return null;
			}
		}
		return art;
	}

	// ".none" only for files the disc really doesn't have, never after a decode problem.
	private static void save(File dir, CtwHotwireArt art, boolean[] tierAbsent) {
		if (!dir.isDirectory() && !dir.mkdirs()) {
			return;
		}
		for (int t = 0; t < TIER_NAMES.length; t++) {
			try {
				if (art.backgrounds[t] != null) {
					try (OutputStream out = new FileOutputStream(new File(dir, TIER_NAMES[t] + ".png"))) {
						art.backgrounds[t].compress(Bitmap.CompressFormat.PNG, 100, out);
					}
				} else if (tierAbsent[t]) {
					new File(dir, TIER_NAMES[t] + ".none").createNewFile();
				}
			} catch (IOException e) {
				Log.w(TAG, "CTW: art cache: " + e);
			}
		}
	}

	private static void withToc(DuoModContext host, FileListener listener) {
		DuoStatus s = host.getStatus();
		String key = s.gameId + "_" + s.discVersion;
		if (tocData != null && key.equals(tocKey)) {
			listener.onFile(tocData);
			return;
		}
		readWhole(host, TOC_PATH, toc -> {
			if (toc == null || toc.length == 0 || toc.length % 12 != 0) {
				listener.onFile(null);
				return;
			}
			tocKey = key;
			tocData = toc;
			listener.onFile(toc);
		});
	}

	// size bytes at offset, in requests of at most 1 MB.
	private static void readRange(DuoModContext host, String path, long offset, int size, FileListener listener) {
		if (size == 0) {
			listener.onFile(new byte[0]);
			return;
		}
		readChunk(host, path, offset, new byte[size], 0, listener);
	}

	private static void readChunk(DuoModContext host, String path, long offset, byte[] out, int done, FileListener listener) {
		int n = Math.min(MAX_READ, out.length - done);
		boolean queued = host.readGameFile(path, (int)(offset + done), n, data -> {
			if (data == null || data.length != n) {
				listener.onFile(null);
				return;
			}
			System.arraycopy(data, 0, out, done, n);
			if (done + n == out.length) {
				listener.onFile(out);
			} else {
				readChunk(host, path, offset, out, done + n, listener);
			}
		});
		if (!queued) {
			listener.onFile(null);
		}
	}

	// A whole file of unknown size: reads 1 MB at a time until a short read.
	private static void readWhole(DuoModContext host, String path, FileListener listener) {
		readWholeFrom(host, path, new ByteArrayOutputStream(), listener);
	}

	private static void readWholeFrom(DuoModContext host, String path, ByteArrayOutputStream acc, FileListener listener) {
		boolean queued = host.readGameFile(path, acc.size(), MAX_READ, data -> {
			if (data == null) {
				// Past the end of a file that's a whole number of requests long, or a failed read.
				listener.onFile(acc.size() > 0 ? acc.toByteArray() : null);
				return;
			}
			acc.write(data, 0, data.length);
			if (data.length < MAX_READ) {
				listener.onFile(acc.toByteArray());
			} else {
				readWholeFrom(host, path, acc, listener);
			}
		});
		if (!queued) {
			listener.onFile(null);
		}
	}

	private static int u16(byte[] d, int off) {
		return (d[off] & 0xff) | (d[off + 1] & 0xff) << 8;
	}

	private static int s32(byte[] d, int off) {
		return (d[off] & 0xff) | (d[off + 1] & 0xff) << 8 | (d[off + 2] & 0xff) << 16 | (d[off + 3] & 0xff) << 24;
	}
}
