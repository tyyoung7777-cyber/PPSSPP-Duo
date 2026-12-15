package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

// Dumpster weapon stash (dumpsterweaponstashapp, app type 60). DS (ov170): dig through the trash
// with the stylus to find the stash. PSP: the app tests presses of Cross, Triangle, L and R (pad
// +0x58 at 0x08BB68B0 and nearby) and two actions through 0x08890E68 (0x2C, 0x27). Swiping left or
// right presses L or R, a tap presses Cross; Triangle is a soft button.
final class CtwDumpsterScreen extends CtwScreen {
	static final int TYPE = 60;
	static final int VTABLE = 0x08BB87C0;
	static final int CROSS = 0x4000, TRIANGLE = 0x1000, L = 0x100, R = 0x200;
	static final float SWIPE = 24;

	private final CtwTouchKit.SoftButton tri = new CtwTouchKit.SoftButton(208, 170, 252, 188, "Exit", TRIANGLE, false);
	private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG);
	private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final RectF dst = new RectF();
	private boolean touching;
	private boolean swiped;
	private float x0, y0;

	@Override int appType() { return TYPE; }
	@Override int vtable() { return VTABLE; }
	@Override int appSize() { return 0x284; }
	// Red dumpster; the green one is Green_dumpsterbackground / Green_dumpfrontground with
	// greendumpscreenpalette.pal.
	@Override String[] backgrounds() { return new String[] {"dumpsterbackground", "dumpfrontbackground"}; }
	@Override String palette() { return "DumpsterScreenPaletteBg.pal"; }

	@Override
	void onState(byte[] app) {}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		CtwTouchKit.drawBackgrounds(canvas, bg, bmp, dst);
		tri.draw(canvas, fill, text);
		text.setTextSize(9);
		canvas.drawText("Swipe to dig, tap to grab", 128, 14, text);
	}

	@Override
	void onTouch(int action, float x, float y) {
		switch (action) {
		case TOUCH_DOWN:
			if (tri.onDown(input, x, y)) {
				return;
			}
			touching = true;
			swiped = false;
			x0 = x;
			y0 = y;
			break;
		case TOUCH_MOVE:
			if (touching && !swiped && Math.abs(x - x0) > SWIPE && Math.abs(x - x0) > Math.abs(y - y0)) {
				input.tap(x > x0 ? R : L, 100);
				swiped = true;
			}
			break;
		case TOUCH_UP:
			tri.onUp(input);
			if (touching) {
				touching = false;
				if (!swiped && Math.abs(x - x0) < 6 && Math.abs(y - y0) < 6) {
					input.tap(CROSS, 100);
				}
			}
			break;
		default:
			break;
		}
	}

	@Override
	void reset() {
		touching = false;
		tri.down = false;
		input.releaseAll();
	}
}
