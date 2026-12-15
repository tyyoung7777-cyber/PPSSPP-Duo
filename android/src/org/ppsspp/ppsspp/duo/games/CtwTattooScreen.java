package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

// Tattoo parlour (tattooingapp, app type 67). DS (ov161): trace the faded pattern with the stylus.
// PSP: "Use the stick to copy the gestures", Circle quits. The finger's direction of travel drives
// the stick, so tracing the pattern pushes the stick the way the pattern goes.
final class CtwTattooScreen extends CtwScreen {
	static final int TYPE = 67;
	static final int VTABLE = 0x08BBA440;
	static final int CIRCLE = 0x2000;
	// Centre the stick when the finger rests this long.
	static final long REST_NS = 120_000_000L;

	private final CtwTouchKit.MotionStick stick = new CtwTouchKit.MotionStick();
	private final CtwTouchKit.SoftButton quit = new CtwTouchKit.SoftButton(206, 170, 252, 188, "Quit", CIRCLE, false);
	private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG);
	private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint trail = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final RectF dst = new RectF();
	private final float[] trailX = new float[32], trailY = new float[32];
	private int trailN;
	private boolean tracing;
	private boolean stickOut;

	CtwTattooScreen() {
		trail.setStyle(Paint.Style.STROKE);
		trail.setStrokeWidth(3);
		trail.setColor(0xC0202020);
	}

	@Override int appType() { return TYPE; }
	@Override int vtable() { return VTABLE; }
	@Override int appSize() { return 0x170; }
	// The customer's arm; back and chest are "behindbackground" and "frontbackground".
	@Override String[] backgrounds() { return new String[] {"armbackground"}; }
	@Override String palette() { return "TattooBottomPaletteBg.pal"; }

	@Override
	void onState(byte[] app) {
		if (tracing && stick.rested(System.nanoTime(), REST_NS) && stickOut) {
			input.setStick(0, 0);
			stickOut = false;
		}
	}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		CtwTouchKit.drawBackgrounds(canvas, bg, bmp, dst);
		for (int i = 1; i < trailN; i++) {
			canvas.drawLine(trailX[i - 1], trailY[i - 1], trailX[i], trailY[i], trail);
		}
		quit.draw(canvas, fill, text);
		if (!tracing) {
			text.setTextSize(9);
			canvas.drawText("Trace the tattoo with your finger", 128, 14, text);
		}
	}

	@Override
	void onTouch(int action, float x, float y) {
		switch (action) {
		case TOUCH_DOWN:
			if (quit.onDown(input, x, y)) {
				return;
			}
			tracing = true;
			trailN = 0;
			addTrail(x, y);
			stick.down(x, y);
			break;
		case TOUCH_MOVE:
			if (!tracing) {
				return;
			}
			addTrail(x, y);
			float[] s = stick.move(x, y);
			if (s != null) {
				input.setStick(s[0], s[1]);
				stickOut = true;
			}
			break;
		case TOUCH_UP:
			quit.onUp(input);
			if (tracing) {
				tracing = false;
				stick.up();
				input.setStick(0, 0);
				stickOut = false;
			}
			break;
		default:
			break;
		}
	}

	private void addTrail(float x, float y) {
		if (trailN == trailX.length) {
			System.arraycopy(trailX, 1, trailX, 0, trailN - 1);
			System.arraycopy(trailY, 1, trailY, 0, trailN - 1);
			trailN--;
		}
		trailX[trailN] = x;
		trailY[trailN] = y;
		trailN++;
	}

	@Override
	void reset() {
		tracing = false;
		trailN = 0;
		stick.up();
		quit.down = false;
		input.releaseAll();
		stickOut = false;
	}
}
