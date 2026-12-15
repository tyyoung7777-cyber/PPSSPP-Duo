package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;

// Searching bodies (searchingbodiesapp, type 62). DS: touch the body's pockets, then the wallet
// ("Touch the wallet."). PSP: the stick moves the hand (stick reads at 0x08BB2A78/0x08BB2AA4,
// 0x08BB3220, 0x08BB4A38, 0x08BB4BFC) and action 0x2B (Cross) searches/grabs (0x08BB2A60).
// Touch: the whole screen is a trackpad (the hand follows the finger), a tap presses Cross.
final class CtwSearchBodyScreen extends CtwBatch3Screen {
	static final int TYPE = 62;
	static final int VTABLE = 0x08BB42C8;

	private final CtwTouchKit3.Trackpad pad = new CtwTouchKit3.Trackpad();

	@Override int appType() { return TYPE; }
	@Override int vtable() { return VTABLE; }
	@Override int appSize() { return 0x158; }
	@Override String[] backgrounds() { return new String[] {"deadbodybackground"}; }
	@Override String palette() { return "BodyScreenPaletteBg.pal"; }

	@Override
	void idle() {
		if (pad.idle(now())) {
			input.setStick(0, 0);
		}
	}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		drawBackgrounds(canvas, bg);
		if (pad.down) {
			stroke.setColor(0xA0FFFFFF);
			stroke.setStrokeWidth(2);
			canvas.drawCircle(pad.lastX, pad.lastY, 10, stroke);
		}
		CtwTouchKit3.drawHint(canvas, "Drag to move your hand, tap to search", fill, text);
	}

	@Override
	void onTouch(int action, float x, float y) {
		long t = now();
		switch (action) {
		case TOUCH_DOWN:
			pad.down(x, y, t);
			break;
		case TOUCH_MOVE: {
			float[] s = pad.move(x, y, t);
			if (s != null) {
				input.setStick(s[0], s[1]);
			}
			break;
		}
		case TOUCH_UP:
			input.setStick(0, 0);
			if (pad.up(t)) {
				input.tap(CtwTouchKit3.CROSS, CtwTouchKit3.TAP_MS);
			}
			break;
		default:
			break;
		}
	}

	@Override
	void reset() {
		pad.up(now());
		input.releaseAll();
	}
}
