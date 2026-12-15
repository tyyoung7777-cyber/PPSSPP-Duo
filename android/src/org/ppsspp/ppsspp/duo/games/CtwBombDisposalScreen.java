package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;

import org.ppsspp.ppsspp.duo.DuoNative;

// Bomb disposal (PSP bombdisposalapp, app type 59; DS ov130).
// DS: touch a wire to read its voltage on the meter, swipe across the highest one to cut it.
// PSP: the stick picks a wire while Cross is held to read it, Circle cuts. Here: a finger down
// on the wires holds Cross and its drag steers the stick; a fast swipe, or the CUT button, taps
// Circle.
final class CtwBombDisposalScreen extends CtwPadScreen {
	static final int TYPE = 59;
	static final int VTABLE = 0x08BB6498;

	int phase;  // P+0x11C: 0 choosing, 3 done (read by the PSP update at 0x08BB5C90)

	CtwBombDisposalScreen() {
		pads.add(new Pad(new RectF(8, 24, 200, 184), 40, DuoNative.CTRL_CROSS));
		buttons.add(new Button(new RectF(206, 140, 250, 184), DuoNative.CTRL_CIRCLE, "CUT"));
		swipeMask = DuoNative.CTRL_CIRCLE;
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
		return 0x190;
	}

	@Override
	String[] backgrounds() {
		return new String[] {"disposal_background"};
	}

	@Override
	String palette() {
		return "disposalbackgroundpalette.pal";
	}

	@Override
	void onState(byte[] app) {
		phase = u32(app, 0x11C);
	}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		drawBackgrounds(canvas, bg, 0);
		drawControls(canvas);
		drawHint(canvas, "Hold a wire to read it, drag to pick another, swipe to cut");
	}
}
