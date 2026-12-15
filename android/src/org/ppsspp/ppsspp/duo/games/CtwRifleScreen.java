package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

// Sniper rifle assembly (rifleconstructionapp, app type 73). DS (ov167): drag the rifle's parts
// into place in the case. The PSP app doesn't read the pad directly (no +0x54/+0x58 or action
// calls), so it is driven through the framework's input; until that's mapped this screen gives
// a drag-as-stick and tap-as-Cross control over the DS art.
final class CtwRifleScreen extends CtwScreen {
	static final int TYPE = 73;
	static final int VTABLE = 0x08BB5AF0;
	static final int CROSS = 0x4000, CIRCLE = 0x2000;
	// A drag this far (DS px) is full stick; shorter touches without moving are taps.
	static final float DRAG_RANGE = 30;
	static final float TAP_SLOP = 6;

	private final CtwTouchKit.SoftButton back = new CtwTouchKit.SoftButton(208, 170, 252, 188, "Back", CIRCLE, false);
	private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG);
	private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final RectF dst = new RectF();
	private boolean dragging;
	private boolean moved;
	private float x0, y0;

	@Override int appType() { return TYPE; }
	@Override int vtable() { return VTABLE; }
	@Override int appSize() { return 0x1BC; }
	@Override String[] backgrounds() { return new String[] {"SniperRifleCase_BG"}; }
	@Override String palette() { return "SniperScreenPaletteBg.pal"; }

	@Override
	void onState(byte[] app) {}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		CtwTouchKit.drawBackgrounds(canvas, bg, bmp, dst);
		back.draw(canvas, fill, text);
		text.setTextSize(9);
		canvas.drawText("Drag to move a part, tap to place it", 128, 14, text);
	}

	@Override
	void onTouch(int action, float x, float y) {
		switch (action) {
		case TOUCH_DOWN:
			if (back.onDown(input, x, y)) {
				return;
			}
			dragging = true;
			moved = false;
			x0 = x;
			y0 = y;
			break;
		case TOUCH_MOVE:
			if (dragging) {
				float dx = x - x0, dy = y - y0;
				if (Math.abs(dx) > TAP_SLOP || Math.abs(dy) > TAP_SLOP) {
					moved = true;
				}
				if (moved) {
					float m = Math.min(1, Math.max(Math.abs(dx), Math.abs(dy)) / DRAG_RANGE);
					float[] s = CtwTouchKit.square(dx, -dy);
					input.setStick(s[0] * m, s[1] * m);
				}
			}
			break;
		case TOUCH_UP:
			back.onUp(input);
			if (dragging) {
				dragging = false;
				input.setStick(0, 0);
				if (!moved) {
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
		dragging = false;
		back.down = false;
		input.releaseAll();
	}
}
