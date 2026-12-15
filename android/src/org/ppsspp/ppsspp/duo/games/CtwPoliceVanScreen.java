package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;

// Exploding police vans (explodingpolicevansapp, type 70). DS: touch the extinguisher icon and slide
// the way to spray. PSP: "Hold {ff14} and use {ff31} to aim the hose ... Press {ff10} to spray";
// the code holds a table action (0x08891160 at 0x08BB2D04, action from +0x4C) while reading the
// stick (0x08BB2DE4 / 0x08BB2E10), and presses L (action 0x32) / R (action 0x33) with the stick
// at 0x08BB4518. Touch: while the finger is down, hold L and Circle and aim the stick from the
// van's centre towards the finger; L / R buttons tap the triggers.
final class CtwPoliceVanScreen extends CtwBatch3Screen {
	static final int TYPE = 70;
	static final int VTABLE = 0x08BB5168;
	static final float AIM_X = 128, AIM_Y = 100;

	private final CtwTouchKit3.Button[] buttons = {
		new CtwTouchKit3.Button(4, 22, 44, 42, CtwTouchKit3.LTRIGGER, "L"),
		new CtwTouchKit3.Button(212, 22, 252, 42, CtwTouchKit3.RTRIGGER, "R"),
	};
	private CtwTouchKit3.Button held;
	private boolean spraying;
	private float aimX = AIM_X, aimY = AIM_Y;

	@Override int appType() { return TYPE; }
	@Override int vtable() { return VTABLE; }
	@Override int appSize() { return 0x2F0; }
	@Override String[] backgrounds() { return new String[] {"Policevan_background", "swatvan_2"}; }
	@Override String palette() { return "ExpPolicevanPaletteBg.pal"; }

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		drawBackgrounds(canvas, bg);
		if (spraying) {
			stroke.setColor(0xC0D8F0FF);
			stroke.setStrokeWidth(4);
			canvas.drawLine(AIM_X, 190, aimX, aimY, stroke);
		}
		CtwTouchKit3.drawButtons(canvas, buttons, fill, text);
		CtwTouchKit3.drawHint(canvas, "Touch where to spray", fill, text);
	}

	@Override
	void onTouch(int action, float x, float y) {
		switch (action) {
		case TOUCH_DOWN:
			held = CtwTouchKit3.hit(buttons, x, y);
			if (held != null) {
				held.held = true;
				input.setButton(held.mask, true);
				return;
			}
			spraying = true;
			input.setButton(CtwTouchKit3.LTRIGGER, true);
			input.setButton(CtwTouchKit3.CIRCLE, true);
			aim(x, y);
			break;
		case TOUCH_MOVE:
			if (spraying) {
				aim(x, y);
			}
			break;
		case TOUCH_UP:
			if (held != null) {
				held.held = false;
				input.setButton(held.mask, false);
				held = null;
			}
			if (spraying) {
				spraying = false;
				input.setStick(0, 0);
				input.setButton(CtwTouchKit3.CIRCLE, false);
				input.setButton(CtwTouchKit3.LTRIGGER, false);
			}
			break;
		default:
			break;
		}
	}

	private void aim(float x, float y) {
		aimX = x;
		aimY = y;
		float[] s = CtwTouchKit3.square(x - AIM_X, y - AIM_Y);
		input.setStick(s[0], s[1]);
	}

	@Override
	void reset() {
		spraying = false;
		held = null;
		for (CtwTouchKit3.Button b : buttons) {
			b.held = false;
		}
		input.releaseAll();
	}
}
