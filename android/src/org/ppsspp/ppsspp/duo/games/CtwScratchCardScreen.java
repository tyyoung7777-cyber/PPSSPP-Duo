package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

// Scratch cards (scratchcardapp, app type 55). DS (ov157): rub the foil off with the stylus. PSP:
// "Keep moving the stick to scratch off the foil"; the app also reads DS B (Cross) and DS A
// (Circle) presses and d-pad left held (shop browsing). Rubbing drives the stick by the finger's
// direction of travel; soft buttons give the rest.
final class CtwScratchCardScreen extends CtwScreen {
	static final int TYPE = 55;
	static final int VTABLE = 0x08BB80C8;
	static final int CROSS = 0x4000, CIRCLE = 0x2000, LEFT = 0x80, RIGHT = 0x20;
	static final long REST_NS = 150_000_000L;

	private final CtwTouchKit.MotionStick stick = new CtwTouchKit.MotionStick();
	private final CtwTouchKit.SoftButton[] buttons = {
		new CtwTouchKit.SoftButton(4, 170, 30, 188, "<", LEFT, false),
		new CtwTouchKit.SoftButton(34, 170, 60, 188, ">", RIGHT, false),
		new CtwTouchKit.SoftButton(160, 170, 204, 188, "OK", CROSS, false),
		new CtwTouchKit.SoftButton(208, 170, 252, 188, "Back", CIRCLE, false),
	};
	private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG);
	private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final RectF dst = new RectF();
	private boolean rubbing;
	private boolean stickOut;

	@Override int appType() { return TYPE; }
	@Override int vtable() { return VTABLE; }
	@Override int appSize() { return 0x75C; }
	// Burger Shot card. The others: scratch_card_ammunation / _lotto / _rich / _wig, each with its
	// own SC_*_BottomScreenPalette*.pal.
	@Override String[] backgrounds() { return new String[] {"SC_burgershot_bg"}; }
	@Override String palette() { return "SC_burgershot_BottomScreenPalette.pal"; }

	@Override
	void onState(byte[] app) {
		if (rubbing && stickOut && stick.rested(System.nanoTime(), REST_NS)) {
			input.setStick(0, 0);
			stickOut = false;
		}
	}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		CtwTouchKit.drawBackgrounds(canvas, bg, bmp, dst);
		for (CtwTouchKit.SoftButton b : buttons) {
			b.draw(canvas, fill, text);
		}
		if (!rubbing) {
			text.setTextSize(9);
			canvas.drawText("Rub the card to scratch it", 128, 14, text);
		}
	}

	@Override
	void onTouch(int action, float x, float y) {
		switch (action) {
		case TOUCH_DOWN:
			for (CtwTouchKit.SoftButton b : buttons) {
				if (b.onDown(input, x, y)) {
					return;
				}
			}
			rubbing = true;
			stick.down(x, y);
			break;
		case TOUCH_MOVE:
			if (rubbing) {
				float[] s = stick.move(x, y);
				if (s != null) {
					input.setStick(s[0], s[1]);
					stickOut = true;
				}
			}
			break;
		case TOUCH_UP:
			for (CtwTouchKit.SoftButton b : buttons) {
				b.onUp(input);
			}
			if (rubbing) {
				rubbing = false;
				stick.up();
				input.setStick(0, 0);
				stickOut = false;
			}
			break;
		default:
			break;
		}
	}

	@Override
	void reset() {
		rubbing = false;
		stick.up();
		for (CtwTouchKit.SoftButton b : buttons) {
			b.down = false;
		}
		input.releaseAll();
		stickOut = false;
	}
}
