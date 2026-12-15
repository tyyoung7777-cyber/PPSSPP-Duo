package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;

// Deed signing (deedapp, type 82). DS: sign on the X with the stylus. PSP: Cross signs and buys
// the property, Circle quits ("Press {ff11} to sign the deed ... Press {ff10} to quit"; the app
// itself has no input calls, the generic yes/no handling reads them). Touch: draw a signature
// stroke over the signing area, then the screen presses Cross; a Quit button presses Circle.
final class CtwDeedScreen extends CtwBatch3Screen {
	static final int TYPE = 82;
	static final int VTABLE = 0x08BB3108;
	// Signing area around the red X of deedbackground.
	static final float SIGN_X0 = 16, SIGN_X1 = 170, SIGN_Y0 = 105, SIGN_Y1 = 188;
	static final float SIGNED_LENGTH = 70;

	private final CtwTouchKit3.Button quit = new CtwTouchKit3.Button(204, 22, 252, 42, CtwTouchKit3.CIRCLE, "Quit");
	private final CtwTouchKit3.Button[] buttons = {quit};
	private final float[] ink = new float[512];
	private int inkCount;
	private float lastX, lastY, length;
	private boolean signing, signed;

	@Override int appType() { return TYPE; }
	@Override int vtable() { return VTABLE; }
	@Override int appSize() { return 0x128; }
	@Override String[] backgrounds() { return new String[] {"deedbackground"}; }
	@Override String palette() { return "deedbackgroundpalette.pal"; }

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		drawBackgrounds(canvas, bg);
		stroke.setColor(0xFF1A2A6C);
		stroke.setStrokeWidth(2);
		for (int i = 0; i + 3 < inkCount; i += 4) {
			canvas.drawLine(ink[i], ink[i + 1], ink[i + 2], ink[i + 3], stroke);
		}
		CtwTouchKit3.drawButtons(canvas, buttons, fill, text);
		CtwTouchKit3.drawHint(canvas, signed ? "Signed" : "Sign on the X to buy the property", fill, text);
	}

	@Override
	void onTouch(int action, float x, float y) {
		switch (action) {
		case TOUCH_DOWN:
			if (quit.contains(x, y)) {
				quit.held = true;
				input.setButton(quit.mask, true);
			} else if (!signed && x > SIGN_X0 && x < SIGN_X1 && y > SIGN_Y0 && y < SIGN_Y1) {
				signing = true;
				lastX = x;
				lastY = y;
			}
			break;
		case TOUCH_MOVE:
			if (signing) {
				float dx = x - lastX, dy = y - lastY;
				length += (float)Math.sqrt(dx * dx + dy * dy);
				if (inkCount + 4 <= ink.length) {
					ink[inkCount++] = lastX;
					ink[inkCount++] = lastY;
					ink[inkCount++] = x;
					ink[inkCount++] = y;
				}
				lastX = x;
				lastY = y;
			}
			break;
		case TOUCH_UP:
			if (quit.held) {
				quit.held = false;
				input.setButton(quit.mask, false);
			}
			if (signing) {
				signing = false;
				if (length >= SIGNED_LENGTH) {
					signed = true;
					input.tap(CtwTouchKit3.CROSS, CtwTouchKit3.TAP_MS);
				}
			}
			break;
		default:
			break;
		}
	}

	@Override
	void reset() {
		inkCount = 0;
		length = 0;
		signing = false;
		signed = false;
		quit.held = false;
		input.releaseAll();
	}
}
