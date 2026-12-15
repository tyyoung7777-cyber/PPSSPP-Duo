package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

// Molotov making at a gas station (molotovmakingapp, app type 57). DS (ov158): fill as many
// bottles as you can before the gas runs out. PSP: the app reads the stick's X (thresholds 0.1 and
// 0.9, at 0x08BB7794 / 0x08BB77CC), d-pad left/right, Down held and Cross held (pad +0x54 / +0x58
// tests). Sliding the finger sideways moves the stick left and right; holding the pump area holds
// Cross; a soft button holds Down.
final class CtwMolotovScreen extends CtwScreen {
	static final int TYPE = 57;
	static final int VTABLE = 0x08BB9800;
	static final int CROSS = 0x4000, DOWN = 0x40, CIRCLE = 0x2000;
	// A slide this far (DS px) from where the finger went down is full stick.
	static final float SLIDE_RANGE = 40;

	private final CtwTouchKit.SoftButton pour = new CtwTouchKit.SoftButton(96, 120, 160, 160, "Pour", CROSS, true);
	private final CtwTouchKit.SoftButton down = new CtwTouchKit.SoftButton(4, 170, 40, 188, "Down", DOWN, true);
	private final CtwTouchKit.SoftButton quit = new CtwTouchKit.SoftButton(208, 170, 252, 188, "Quit", CIRCLE, false);
	private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG);
	private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final RectF dst = new RectF();
	private boolean sliding;
	private float slideX0;

	@Override int appType() { return TYPE; }
	@Override int vtable() { return VTABLE; }
	@Override int appSize() { return 0x32C; }
	// PetrolPump01 is the Put Ron pump; 02 Globe Oil, 03 Terroil. Palette mol_BottomScreenPaletteBG.
	@Override String[] backgrounds() { return new String[] {"PetrolPumpBG", "PetrolPump01"}; }
	@Override String palette() { return "mol_BottomScreenPaletteBG.pal"; }

	@Override
	void onState(byte[] app) {}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		CtwTouchKit.drawBackgrounds(canvas, bg, bmp, dst);
		pour.draw(canvas, fill, text);
		down.draw(canvas, fill, text);
		quit.draw(canvas, fill, text);
		text.setTextSize(9);
		canvas.drawText(sliding ? "<   slide   >" : "Slide to move, hold Pour to fill", 128, 14, text);
	}

	@Override
	void onTouch(int action, float x, float y) {
		switch (action) {
		case TOUCH_DOWN:
			if (pour.onDown(input, x, y) || down.onDown(input, x, y) || quit.onDown(input, x, y)) {
				return;
			}
			sliding = true;
			slideX0 = x;
			break;
		case TOUCH_MOVE:
			if (sliding) {
				float sx = Math.max(-1, Math.min(1, (x - slideX0) / SLIDE_RANGE));
				input.setStick(sx, 0);
			}
			break;
		case TOUCH_UP:
			pour.onUp(input);
			down.onUp(input);
			quit.onUp(input);
			if (sliding) {
				sliding = false;
				input.setStick(0, 0);
			}
			break;
		default:
			break;
		}
	}

	@Override
	void reset() {
		sliding = false;
		pour.down = false;
		down.down = false;
		quit.down = false;
		input.releaseAll();
	}
}
