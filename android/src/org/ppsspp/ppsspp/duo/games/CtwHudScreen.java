package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import org.ppsspp.ppsspp.duo.DuoNative;

// The DS version's lower screen in free roam: the radar circle on the city skyline
// (PDA_HUD_BG_WEAPON), and the full-screen GPS map (PDA_gps_bg) behind a tap on the radar.
//
// PSP data (ULUS10490 1.01):
//   app type 16 = hudapp, vtable 0x08BB7C68 (constructor 0x08BB2674, object 0x350 bytes)
//   0x08C16478  radar object: +0x30/+0x34/+0x38 player position (20.12 fixed, copied from the
//               player ped +0x100/+0x104/+0x108 at 0x089E5528), +0x54 s16 radar angle
//               (= -ped heading +0x130, set at 0x08BB5340 through 0x089E3F0C)
//   0x08D5526C  radar blips, 16 bytes each: u32 x, u32 y (world units + 3540 / + 2520), u8 colour
//               at +8; the count is the u8 at 0x08D55804 (list 0x08D549A0 + 0x518, 0x08A38530/60)
// Touch: the weapon tab presses SELECT (the PSP's weapon select, "{ff28}"), the PDA tab at the top
// presses START ("{ff27}", the PDA). The map is panned and zoomed here only.
final class CtwHudScreen extends CtwScreen implements CtwScreenExtras.Watches, CtwScreenExtras.Files {
	static final int APP_TYPE = 16;
	static final int VTABLE = 0x08BB7C68;

	static final int RADAR = 0x08C16478;
	static final int RADAR_SIZE = 0x90;
	static final int BLIPS = 0x08D5526C;
	static final int BLIP_COUNT = 0x598;  // offset of the u8 count from BLIPS
	static final int BLIPS_SIZE = 0x5A0;
	static final int MAX_BLIPS = 89;

	static final String MAP_SCREEN = "radar_screen.bin";
	static final String MAP_TILES = "radar_tiles.bin";
	static final String MAP_PALETTE = "BottomScreenPaletteBgHUD.pal";

	// DS layout, measured on the backgrounds.
	static final float RADAR_CX = 77.5f, RADAR_CY = 98.5f, RADAR_R = 58;
	static final float WEAPON_X0 = 4, WEAPON_X1 = 42, WEAPON_Y0 = 30, WEAPON_Y1 = 62;
	static final float PDA_X0 = 100, PDA_X1 = 156, PDA_Y0 = 0, PDA_Y1 = 16;
	static final float GPS_X0 = 34, GPS_X1 = 256, GPS_Y0 = 42, GPS_Y1 = 192;
	static final float TOOL_X1 = 33, TOOL_Y0 = 42, TOOL_Y1 = 165;
	static final float BACK_Y0 = 166;

	// Map pixels per DS pixel is 1 / zoom.
	static final float RADAR_ZOOM = 1;
	static final float GPS_ZOOM_MIN = 0.25f, GPS_ZOOM_MAX = 4;

	// Public for the flow test.
	boolean gps;
	float gpsZoom = 1;
	float panX, panY;  // map pixels, GPS view only
	boolean havePlayer;
	float playerMapX, playerMapY;
	int heading;  // 16-bit angle, 0x10000 = full turn
	int blipCount;
	final float[] blipX = new float[MAX_BLIPS];
	final float[] blipY = new float[MAX_BLIPS];
	final int[] blipColour = new int[MAX_BLIPS];

	private byte[] mapScreen, mapTiles, mapPalette;
	private volatile CtwRadarMap map;
	private Bitmap mapBitmap;
	private boolean decoding;

	private boolean dragging;
	private float downX, downY, startPanX, startPanY;

	private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
	private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Rect src = new Rect();
	private final RectF dst = new RectF();
	private final RectF full = new RectF();

	CtwHudScreen() {
		stroke.setStyle(Paint.Style.STROKE);
		text.setColor(0xFFFFFFFF);
		text.setTextSize(9);
		full.set(0, 0, 256, 192);
	}

	@Override
	int appType() {
		return APP_TYPE;
	}

	@Override
	int vtable() {
		return VTABLE;
	}

	@Override
	int appSize() {
		return 0x350;
	}

	@Override
	String[] backgrounds() {
		return new String[] {"PDA_HUD_BG_WEAPON", "PDA_gps_bg"};
	}

	@Override
	String palette() {
		return MAP_PALETTE;
	}

	@Override
	void onState(byte[] app) {
		// Everything shown comes from the radar and the blip list (extra watches).
	}

	@Override
	public int[] extraAddresses() {
		return new int[] {RADAR, BLIPS};
	}

	@Override
	public int[] extraSizes() {
		return new int[] {RADAR_SIZE, BLIPS_SIZE};
	}

	@Override
	public void onExtra(int index, byte[] data) {
		if (data == null) {
			return;
		}
		if (index == 0) {
			int x = u32(data, 0x30), y = u32(data, 0x34);
			playerMapX = CtwRadarMap.mapXFromFixed(x);
			playerMapY = CtwRadarMap.mapYFromFixed(y);
			heading = -(short)u16(data, 0x54) & 0xFFFF;
			havePlayer = true;
		} else if (index == 1) {
			int n = Math.min(data[BLIP_COUNT] & 0xFF, MAX_BLIPS);
			for (int i = 0; i < n; i++) {
				int e = 16 * i;
				blipX[i] = CtwRadarMap.mapXFromBlip(u32(data, e));
				blipY[i] = CtwRadarMap.mapYFromBlip(u32(data, e + 4));
				blipColour[i] = data[e + 8] & 0xFF;
			}
			blipCount = n;
		}
	}

	@Override
	public String[] extraFiles() {
		return new String[] {MAP_SCREEN, MAP_TILES, MAP_PALETTE};
	}

	@Override
	public void onFile(String name, byte[] data) {
		if (MAP_SCREEN.equals(name)) {
			mapScreen = data;
		} else if (MAP_TILES.equals(name)) {
			mapTiles = data;
		} else if (MAP_PALETTE.equals(name)) {
			mapPalette = data;
		}
		if (mapScreen != null && mapTiles != null && mapPalette != null && map == null && !decoding) {
			decoding = true;
			final byte[] s = mapScreen, t = mapTiles, p = mapPalette;
			// 2832x2016 pixels: decode off the UI thread.
			new Thread(() -> map = CtwRadarMap.decode(s, t, p), "CtwRadarMap").start();
		}
	}

	// Test hook: decode on the calling thread.
	void decodeMapNow() {
		map = CtwRadarMap.decode(mapScreen, mapTiles, mapPalette);
	}

	CtwRadarMap map() {
		return map;
	}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		CtwRadarMap m = map;
		if (m != null && mapBitmap == null) {
			// Four flat colours: RGB_565 keeps the 2832x2016 map at about 11 MB. The bitmap holds
			// its own copy of the pixels, so the decoded array can go.
			mapBitmap = Bitmap.createBitmap(m.argb, m.width, m.height, Bitmap.Config.RGB_565);
			map = null;
		}
		if (gps) {
			drawGps(canvas, bg);
		} else {
			drawRadar(canvas, bg);
		}
	}

	private void drawRadar(Canvas canvas, Bitmap[] bg) {
		canvas.drawColor(0xFF000000);
		dst.set(RADAR_CX - RADAR_R, RADAR_CY - RADAR_R, RADAR_CX + RADAR_R, RADAR_CY + RADAR_R);
		drawMap(canvas, playerMapX, playerMapY, RADAR_ZOOM);
		if (bg != null && bg.length > 0 && bg[0] != null) {
			canvas.drawBitmap(bg[0], null, full, bitmapPaint);
		}
		for (int i = 0; i < blipCount; i++) {
			float dx = (blipX[i] - playerMapX) * RADAR_ZOOM, dy = (blipY[i] - playerMapY) * RADAR_ZOOM;
			float d = (float)Math.sqrt(dx * dx + dy * dy);
			float r = RADAR_R - 4;
			if (d > r) {
				// Off the radar: pin to the edge, like the game.
				dx *= r / d;
				dy *= r / d;
			}
			drawBlip(canvas, RADAR_CX + dx, RADAR_CY + dy, blipColour[i]);
		}
		if (havePlayer) {
			drawPlayer(canvas, RADAR_CX, RADAR_CY);
		}
		drawStatusPlaceholders(canvas);
	}

	private void drawGps(Canvas canvas, Bitmap[] bg) {
		canvas.drawColor(0xFF000000);
		float cx = (GPS_X0 + GPS_X1) / 2, cy = (GPS_Y0 + GPS_Y1) / 2;
		float hw = (GPS_X1 - GPS_X0) / 2, hh = (GPS_Y1 - GPS_Y0) / 2;
		dst.set(GPS_X0, GPS_Y0, GPS_X1, GPS_Y1);
		float mx = playerMapX + panX, my = playerMapY + panY;
		drawMapRect(canvas, mx - hw / gpsZoom, my - hh / gpsZoom, mx + hw / gpsZoom, my + hh / gpsZoom);
		if (bg != null && bg.length > 1 && bg[1] != null) {
			canvas.drawBitmap(bg[1], null, full, bitmapPaint);
		}
		for (int i = 0; i < blipCount; i++) {
			float x = cx + (blipX[i] - mx) * gpsZoom, y = cy + (blipY[i] - my) * gpsZoom;
			if (x >= GPS_X0 && x < GPS_X1 && y >= GPS_Y0 && y < GPS_Y1) {
				drawBlip(canvas, x, y, blipColour[i]);
			}
		}
		if (havePlayer) {
			float x = cx + (playerMapX - mx) * gpsZoom, y = cy + (playerMapY - my) * gpsZoom;
			if (x >= GPS_X0 && x < GPS_X1 && y >= GPS_Y0 && y < GPS_Y1) {
				drawPlayer(canvas, x, y);
			}
		}
		text.setTextSize(8);
		canvas.drawText("+", 13, 70, text);
		canvas.drawText("-", 14, 140, text);
		canvas.drawText(String.format("x%s", gpsZoom >= 1 ? String.valueOf((int)gpsZoom) : "1/" + (int)(1 / gpsZoom)), 4, 104, text);
	}

	// The map square around (mx, my), into dst.
	private void drawMap(Canvas canvas, float mx, float my, float zoom) {
		float hw = (dst.right - dst.left) / 2 / zoom, hh = (dst.bottom - dst.top) / 2 / zoom;
		drawMapRect(canvas, mx - hw, my - hh, mx + hw, my + hh);
	}

	private void drawMapRect(Canvas canvas, float x0, float y0, float x1, float y1) {
		if (mapBitmap == null) {
			fill.setColor(0xFF4A5468);
			canvas.drawRect(dst, fill);
			return;
		}
		src.set(Math.round(x0), Math.round(y0), Math.round(x1), Math.round(y1));
		canvas.drawBitmap(mapBitmap, src, dst, bitmapPaint);
	}

	private void drawBlip(Canvas canvas, float x, float y, int colour) {
		fill.setColor(blipRgb(colour));
		canvas.drawCircle(x, y, 3, fill);
		stroke.setColor(0xFF000000);
		stroke.setStrokeWidth(1);
		canvas.drawCircle(x, y, 3, stroke);
	}

	// Blip colour numbers aren't mapped to the game's palette yet: distinct placeholders.
	static int blipRgb(int colour) {
		switch (colour) {
		case 0: return 0xFFFFFFFF;
		case 1: return 0xFFE53935;
		case 2: return 0xFF43A047;
		case 3: return 0xFF1E88E5;
		case 4: return 0xFFFDD835;
		case 5: return 0xFFEC407A;
		case 6: return 0xFF8E24AA;
		default: return 0xFFBDBDBD;
		}
	}

	// North up. The game's heading: 0 faces +Y (north), counter-clockwise positive (unverified).
	private void drawPlayer(Canvas canvas, float x, float y) {
		double a = heading * (Math.PI * 2 / 65536);
		float dx = (float)-Math.sin(a), dy = (float)-Math.cos(a);
		stroke.setColor(0xFFFFFFFF);
		stroke.setStrokeWidth(2);
		canvas.drawLine(x, y, x + dx * 8, y + dy * 8, stroke);
		fill.setColor(0xFFFFFFFF);
		canvas.drawCircle(x, y, 3, fill);
		fill.setColor(0xFFE53935);
		canvas.drawCircle(x, y, 2, fill);
	}

	// Money, wanted level and health aren't read yet.
	private void drawStatusPlaceholders(Canvas canvas) {
		text.setTextSize(10);
		canvas.drawText("$ --------", 150, 40, text);
		stroke.setColor(0xFFFFFFFF);
		stroke.setStrokeWidth(1);
		for (int i = 0; i < 6; i++) {
			canvas.drawCircle(156 + i * 15, 58, 5, stroke);
		}
		dst.set(150, 70, 246, 78);
		canvas.drawRect(dst, stroke);
	}

	@Override
	void onTouch(int action, float x, float y) {
		if (!gps) {
			if (action != TOUCH_DOWN) {
				return;
			}
			if (in(x, y, WEAPON_X0, WEAPON_Y0, WEAPON_X1, WEAPON_Y1)) {
				input.tap(DuoNative.CTRL_SELECT, 120);
			} else if (in(x, y, PDA_X0, PDA_Y0, PDA_X1, PDA_Y1)) {
				input.tap(DuoNative.CTRL_START, 120);
			} else if (dist(x, y, RADAR_CX, RADAR_CY) <= RADAR_R) {
				gps = true;
				panX = 0;
				panY = 0;
			}
			return;
		}
		switch (action) {
		case TOUCH_DOWN:
			if (x < TOOL_X1 && y >= BACK_Y0) {
				gps = false;
			} else if (x < TOOL_X1 && y >= TOOL_Y0 && y < (TOOL_Y0 + TOOL_Y1) / 2) {
				gpsZoom = Math.min(GPS_ZOOM_MAX, gpsZoom * 2);
			} else if (x < TOOL_X1 && y >= (TOOL_Y0 + TOOL_Y1) / 2 && y < TOOL_Y1) {
				gpsZoom = Math.max(GPS_ZOOM_MIN, gpsZoom / 2);
			} else if (in(x, y, GPS_X0, GPS_Y0, GPS_X1, GPS_Y1)) {
				dragging = true;
				downX = x;
				downY = y;
				startPanX = panX;
				startPanY = panY;
			}
			break;
		case TOUCH_MOVE:
			if (dragging) {
				panX = startPanX - (x - downX) / gpsZoom;
				panY = startPanY - (y - downY) / gpsZoom;
			}
			break;
		case TOUCH_UP:
			dragging = false;
			break;
		default:
			break;
		}
	}

	@Override
	void reset() {
		gps = false;
		dragging = false;
		panX = 0;
		panY = 0;
		if (input != null) {
			input.releaseAll();
		}
	}

	private static boolean in(float x, float y, float x0, float y0, float x1, float y1) {
		return x >= x0 && x < x1 && y >= y0 && y < y1;
	}

	private static float dist(float ax, float ay, float bx, float by) {
		float dx = ax - bx, dy = ay - by;
		return (float)Math.sqrt(dx * dx + dy * dy);
	}
}
