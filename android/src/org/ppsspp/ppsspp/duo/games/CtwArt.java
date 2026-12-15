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
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

// Bottom-screen art for GTA: Chinatown Wars (PSP), read from the player's own disc. The PSP version
// still carries the DS backgrounds in ROM.WAD, so nothing ships with the app.
//
// ROM.TOC: 12-byte records (u32 name hash, u32 offset, u32 size), sorted by hash. The hash is Jenkins
// one-at-a-time over the upper-case name. A background is a DS tile map: <base>_screen.bin is u16 width
// and height in tiles, then u16 entries (tile:10, hflip:1, vflip:1, palette:4); <base>_tiles.bin holds
// 8x8 tiles, 8bpp when it has 64 bytes for every tile the map uses, else 4bpp; the palette is BGR555
// and index 0 is transparent.
final class CtwArt {
	interface Listener {
		// On the UI thread, possibly before loadBackgrounds() returns (cached art). bg[i] is null when
		// that background isn't on the disc or couldn't be read; bg itself is null if ROM.TOC couldn't
		// be read.
		void onBackgrounds(Bitmap[] bg);
	}

	interface FileListener {
		// On the UI thread. data is null if the file isn't on the disc or couldn't be read.
		void onFile(byte[] data);
	}

	static final int WIDTH = 256, HEIGHT = 192;

	private static final String TAG = "PPSSPPDuo";
	private static final String TOC_PATH = "disc0:/PSP_GAME/USRDIR/WAD/ROM.TOC";
	private static final String WAD_PATH = "disc0:/PSP_GAME/USRDIR/WAD/ROM.WAD";
	private static final int MAX_READ = 1024 * 1024;
	// Bump when the cached pictures change.
	private static final int CACHE_VERSION = 1;

	// The last TOC read, reused by every load.
	private static String tocKey;
	private static byte[] tocData;
	// Decoded backgrounds of this run, by "<base>@<palette>".
	private static final Map<String, Bitmap> memory = new HashMap<>();

	private CtwArt() {}

	// Decodes each <base>_screen.bin + <base>_tiles.bin with the palette, as 256x192 bitmaps.
	static void loadBackgrounds(DuoModContext host, String[] bases, String palette, Listener listener) {
		Bitmap[] out = new Bitmap[bases.length];
		File dir = cacheDir(host);
		boolean all = true;
		for (int i = 0; i < bases.length; i++) {
			String key = key(bases[i], palette);
			Bitmap b = memory.get(key);
			if (b == null && dir != null) {
				File png = new File(dir, key + ".png");
				if (png.isFile()) {
					b = BitmapFactory.decodeFile(png.getPath());
					if (b != null) {
						memory.put(key, b);
					}
				}
			}
			out[i] = b;
			if (b == null && (dir == null || !new File(dir, key + ".none").isFile())) {
				all = false;
			}
		}
		if (all) {
			listener.onBackgrounds(out);
			return;
		}
		withToc(host, toc -> {
			if (toc == null) {
				Log.w(TAG, "CTW: couldn't read ROM.TOC");
				listener.onBackgrounds(null);
				return;
			}
			readFile(host, toc, palette, pal -> new Loader(host, toc, dir, bases, palette, pal, out, listener).step(0));
		});
	}

	// Reads one file of ROM.WAD by name, e.g. "mini_BottomScreenPaletteSprite.pal".
	static void readFile(DuoModContext host, String name, FileListener listener) {
		withToc(host, toc -> {
			if (toc == null) {
				listener.onFile(null);
				return;
			}
			readFile(host, toc, name, listener);
		});
	}

	private static void readFile(DuoModContext host, byte[] toc, String name, FileListener listener) {
		long[] entry = findInToc(toc, hash(name));
		if (entry == null) {
			listener.onFile(null);
			return;
		}
		readRange(host, WAD_PATH, entry[0], (int)entry[1], listener);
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
		if (screen.length < 4 || pal.length < 4) {
			return null;
		}
		int w = u16(screen, 0);
		// Bit 15 of the height marks 4bpp tiles (the sinking car's layers).
		boolean force4bpp = (u16(screen, 2) & 0x8000) != 0;
		int h = u16(screen, 2) & 0x7FFF;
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
		boolean bpp8 = !force4bpp && tiles.length >= (maxTile + 1) * 64 && colors > 16;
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

	// Reads each missing background's map and tiles, one request after another.
	private static final class Loader {
		private final DuoModContext host;
		private final byte[] toc;
		private final File dir;
		private final String[] bases;
		private final String palette;
		private final byte[] pal;
		private final Bitmap[] out;
		private final Listener listener;
		private byte[] screen;

		Loader(DuoModContext host, byte[] toc, File dir, String[] bases, String palette, byte[] pal, Bitmap[] out, Listener listener) {
			this.host = host;
			this.toc = toc;
			this.dir = dir;
			this.bases = bases;
			this.palette = palette;
			this.pal = pal;
			this.out = out;
			this.listener = listener;
		}

		void step(int i) {
			while (i < bases.length && out[i] != null) {
				i++;
			}
			if (i >= bases.length) {
				listener.onBackgrounds(out);
				return;
			}
			final int n = i;
			String key = key(bases[n], palette);
			boolean onDisc = pal != null && findInToc(toc, hash(bases[n] + "_screen.bin")) != null && findInToc(toc, hash(bases[n] + "_tiles.bin")) != null;
			if (!onDisc) {
				if (findInToc(toc, hash(palette)) == null || pal != null) {
					mark(dir, key);
				}
				step(n + 1);
				return;
			}
			readFile(host, toc, bases[n] + "_screen.bin", s -> {
				screen = s;
				readFile(host, toc, bases[n] + "_tiles.bin", t -> {
					if (screen != null && t != null) {
						int[] pixels = decodeBackground(screen, t, pal);
						if (pixels != null) {
							Bitmap b = Bitmap.createBitmap(pixels, WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
							out[n] = b;
							memory.put(key, b);
							save(dir, key, b);
						}
					}
					step(n + 1);
				});
			});
		}
	}

	private static String key(String base, String palette) {
		String p = palette.toLowerCase(Locale.ROOT);
		if (p.endsWith(".pal")) {
			p = p.substring(0, p.length() - 4);
		}
		return base.toLowerCase(Locale.ROOT) + "@" + p;
	}

	private static File cacheDir(DuoModContext host) {
		DuoStatus s = host.getStatus();
		File files = host.getContext().getFilesDir();
		if (s == null || files == null) {
			return null;
		}
		return new File(files, "duo/ctw/" + s.gameId + "_" + s.discVersion + "_" + CACHE_VERSION);
	}

	private static void save(File dir, String key, Bitmap b) {
		if (dir == null || (!dir.isDirectory() && !dir.mkdirs())) {
			return;
		}
		try (OutputStream o = new FileOutputStream(new File(dir, key + ".png"))) {
			b.compress(Bitmap.CompressFormat.PNG, 100, o);
		} catch (IOException e) {
			Log.w(TAG, "CTW: art cache: " + e);
		}
	}

	// Only for files the disc really doesn't have, never after a read or decode problem.
	private static void mark(File dir, String key) {
		if (dir == null || (!dir.isDirectory() && !dir.mkdirs())) {
			return;
		}
		try {
			new File(dir, key + ".none").createNewFile();
		} catch (IOException e) {
			Log.w(TAG, "CTW: art cache: " + e);
		}
	}

	private static void withToc(DuoModContext host, FileListener listener) {
		DuoStatus s = host.getStatus();
		String key = s != null ? s.gameId + "_" + s.discVersion : "";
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
