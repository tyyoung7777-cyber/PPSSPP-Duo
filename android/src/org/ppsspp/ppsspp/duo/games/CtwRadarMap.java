package org.ppsspp.ppsspp.duo.games;

// The city map behind the radar and the GPS, as the DS version draws it: radar_screen.bin and
// radar_tiles.bin from ROM.WAD (the same files are on the PSP disc), coloured with
// BottomScreenPaletteBgHUD.pal (entries 65 buildings, 66 roads, 67 ground, 68 water).
//
// radar_screen.bin: u16 width | 0x8000, u16 height, then width * height u8 tile numbers (354 x 252).
// radar_tiles.bin: 128 tiles of 8x8 pixels, 8 bits per pixel. One map pixel is 2.5 world units.
//
// World to map pixels, from the PSP radar code (0x089E5580): with positions in 20.12 fixed point,
//   map x = ((x + 0x00DD4000) * 0x666) >> 24, map y = ((-y + 0x009D8000) * 0x666) >> 24
// i.e. ((X + 3540) * 0.4, (2520 - Y) * 0.4) in world units.
final class CtwRadarMap {
	static final int TILE = 8;

	final int width;   // pixels
	final int height;
	final int[] argb;

	private CtwRadarMap(int width, int height, int[] argb) {
		this.width = width;
		this.height = height;
		this.argb = argb;
	}

	// Null when the files don't look like the radar map.
	static CtwRadarMap decode(byte[] screen, byte[] tiles, byte[] pal) {
		if (screen == null || tiles == null || pal == null || screen.length < 4 || pal.length < 512) {
			return null;
		}
		int tw = (screen[0] & 0xFF | (screen[1] & 0xFF) << 8) & 0x7FFF;
		int th = screen[2] & 0xFF | (screen[3] & 0xFF) << 8;
		if (tw == 0 || th == 0 || screen.length < 4 + tw * th) {
			return null;
		}
		int tileCount = tiles.length / 64;
		int[] colors = new int[256];
		for (int i = 0; i < 256; i++) {
			int v = pal[2 * i] & 0xFF | (pal[2 * i + 1] & 0xFF) << 8;
			int r = (v & 31) * 255 / 31, g = (v >> 5 & 31) * 255 / 31, b = (v >> 10 & 31) * 255 / 31;
			colors[i] = 0xFF000000 | r << 16 | g << 8 | b;
		}
		int w = tw * TILE, h = th * TILE;
		int[] out = new int[w * h];
		for (int ty = 0; ty < th; ty++) {
			for (int tx = 0; tx < tw; tx++) {
				int t = screen[4 + ty * tw + tx] & 0xFF;
				if (t >= tileCount) {
					continue;
				}
				int src = t * 64;
				int dst = ty * TILE * w + tx * TILE;
				for (int y = 0; y < TILE; y++) {
					for (int x = 0; x < TILE; x++) {
						out[dst + y * w + x] = colors[tiles[src + y * TILE + x] & 0xFF];
					}
				}
			}
		}
		return new CtwRadarMap(w, h, out);
	}

	// Positions in 20.12 fixed point (the radar's copy of the player position, +0x30 / +0x34).
	static float mapXFromFixed(int x) {
		return ((long)x + 0x00DD4000L) * 0x666L / (float)(1 << 24);
	}

	static float mapYFromFixed(int y) {
		return (-(long)y + 0x009D8000L) * 0x666L / (float)(1 << 24);
	}

	// Radar blips keep whole world units offset by (3540, 2520) (0x08A2AEE8).
	static float mapXFromBlip(int bx) {
		return bx * 0x666 / 4096f;
	}

	static float mapYFromBlip(int by) {
		return (5040 - by) * 0x666 / 4096f;
	}
}
