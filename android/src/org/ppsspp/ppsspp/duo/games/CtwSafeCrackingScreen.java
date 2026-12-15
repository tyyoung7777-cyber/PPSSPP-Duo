package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;

import org.ppsspp.ppsspp.duo.DuoNative;

// Safe cracking (PSP safecrackingapp, app type 74; DS ov168).
// DS: rotate the dial slowly until the meter peaks, three times.
// PSP: the dial follows the stick's direction (0x08BB4110: stick X/Y, normalized, to an angle);
// Cross enters the number. Here: the finger turns the dial around its centre (the stick points
// from the centre to the finger) and ENTER taps Cross.
final class CtwSafeCrackingScreen extends CtwPadScreen {
	static final int TYPE = 74;
	static final int VTABLE = 0x08BB5810;

	CtwSafeCrackingScreen() {
		dials.add(new Dial(118, 104, 6, 90, 0));
		buttons.add(new Button(new RectF(206, 140, 250, 184), DuoNative.CTRL_CROSS, "ENTER"));
	}

	@Override
	int appType() {
		return TYPE;
	}

	@Override
	int vtable() {
		return VTABLE;
	}

	@Override
	int appSize() {
		return 0x1A4;
	}

	@Override
	String[] backgrounds() {
		return new String[] {"SafeCrackingBG"};
	}

	@Override
	String palette() {
		return "SafeScreenPaletteBg.pal";
	}

	@Override
	void onState(byte[] app) {
	}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		drawBackgrounds(canvas, bg, 0);
		drawControls(canvas);
		drawHint(canvas, "Turn the dial slowly until the meter peaks, then ENTER");
	}
}
