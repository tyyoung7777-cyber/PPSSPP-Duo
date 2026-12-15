package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;

// Drug van slashing (drugvanslashapp, type 68). DS: slash the door panel with the knife by swiping.
// PSP: a table of zones (0x20-byte records, built at 0x08BB3300) each holds an action that is
// checked with "held" (0x08891160 at 0x08BB2FC4, action from +0x54); Cross (action 0x2F) is
// checked with "pressed" at 0x08BB3CFC. Touch: swiping over the panel holds Cross and steers the
// stick along the swipe; a tap presses Cross.
final class CtwVanSlashScreen extends CtwBatch3Screen {
	static final int TYPE = 68;
	static final int VTABLE = 0x08BB4470;

	private final CtwTouchKit3.Trackpad pad = new CtwTouchKit3.Trackpad();
	private boolean crossHeld;
	private float slashX0, slashY0, slashX1, slashY1;
	private boolean showSlash;

	@Override int appType() { return TYPE; }
	@Override int vtable() { return VTABLE; }
	@Override int appSize() { return 0x348; }
	@Override String[] backgrounds() { return new String[] {"van_slash_bg"}; }
	@Override String palette() { return "DrugVanSlashingPaletteBg.pal"; }

	@Override
	void idle() {
		if (pad.idle(now())) {
			input.setStick(0, 0);
		}
	}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		drawBackgrounds(canvas, bg);
		if (showSlash) {
			stroke.setColor(0xFFE8E8E8);
			stroke.setStrokeWidth(3);
			canvas.drawLine(slashX0, slashY0, slashX1, slashY1, stroke);
		}
		CtwTouchKit3.drawHint(canvas, "Swipe across the panel to slash it", fill, text);
	}

	@Override
	void onTouch(int action, float x, float y) {
		long t = now();
		switch (action) {
		case TOUCH_DOWN:
			pad.down(x, y, t);
			slashX0 = slashX1 = x;
			slashY0 = slashY1 = y;
			showSlash = true;
			break;
		case TOUCH_MOVE: {
			float[] s = pad.move(x, y, t);
			if (s != null) {
				if (!crossHeld) {
					crossHeld = true;
					input.setButton(CtwTouchKit3.CROSS, true);
				}
				input.setStick(s[0], s[1]);
				slashX1 = x;
				slashY1 = y;
			}
			break;
		}
		case TOUCH_UP:
			input.setStick(0, 0);
			if (crossHeld) {
				crossHeld = false;
				input.setButton(CtwTouchKit3.CROSS, false);
			} else if (pad.up(t)) {
				input.tap(CtwTouchKit3.CROSS, CtwTouchKit3.TAP_MS);
			}
			pad.up(t);
			break;
		default:
			break;
		}
	}

	@Override
	void reset() {
		pad.up(now());
		crossHeld = false;
		showSlash = false;
		input.releaseAll();
	}
}
