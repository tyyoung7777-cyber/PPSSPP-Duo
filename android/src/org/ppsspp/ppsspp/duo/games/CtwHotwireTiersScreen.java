package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;

import org.ppsspp.ppsspp.duo.DuoNative;

// Hotwiring, medium and hard tiers (PSP hotwiringapp, app type 56, tier at P+0x374: 2 medium,
// 3 hard; the easy tier is HotwireView in CtwHotwireMod). DS ov148:
//   medium: unscrew the panel's screws, then join the exposed wire ends;
//   hard: plug in the PDA and type the immobilizer code on its keypad.
// PSP: medium uses the rotary helper (stick turned in circles) for the screws and L+R held
// together (0x08BB3608, hold counter P+0x268) to pull the panel; hard enters the code with the
// stick and Cross. Here: a dial for the screws, an L+R hold button, a drag pad for the wires and
// the code, and the face buttons. Crude; the stage-by-stage layout is still to be mapped.
final class CtwHotwireTiersScreen extends CtwPadScreen {
	static final int TYPE = 56;
	static final int VTABLE = 0x08BB8BA0;

	int tier = 1;
	int stage;
	int direction;
	float progress;
	int hold;  // P+0x268

	CtwHotwireTiersScreen() {
		dials.add(new Dial(80, 100, 4, 60, 0));
		pads.add(new Pad(new RectF(146, 30, 250, 130), 30, 0));
		buttons.add(new Button(new RectF(146, 140, 196, 184), DuoNative.CTRL_LTRIGGER | DuoNative.CTRL_RTRIGGER, "PULL"));
		buttons.add(new Button(new RectF(202, 140, 226, 184), DuoNative.CTRL_CROSS, "B"));
		buttons.add(new Button(new RectF(228, 140, 252, 184), DuoNative.CTRL_CIRCLE, "A"));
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
	String[] backgrounds() {
		return new String[] {"hw_easy", "hw_medium", "hw_bluescreen", "hw_hard"};
	}

	@Override
	String palette() {
		return "mini_BottomScreenPalette.pal";
	}

	// The framework uses this screen for tiers above easy.
	static boolean handles(byte[] app) {
		return u32(app, 0x374) >= 2;
	}

	@Override
	void onState(byte[] app) {
		tier = u32(app, 0x374);
		stage = u32(app, 0xF8);
		direction = u32(app, 0x3A0);
		progress = f32(app, 0x3E0);
		hold = u32(app, 0x268);
	}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		if (tier >= 3) {
			drawBackgrounds(canvas, bg, 2, 3);
		} else {
			drawBackgrounds(canvas, bg, 1);
		}
		drawControls(canvas);
		if (progress > 0 && progress <= 1) {
			stroke.setStrokeWidth(3);
			stroke.setColor(0xFF4CC38A);
			Dial d = dials.get(0);
			tmp.set(d.cx - d.rMax - 4, d.cy - d.rMax - 4, d.cx + d.rMax + 4, d.cy + d.rMax + 4);
			canvas.drawArc(tmp, -90, (direction == 1 ? 360 : -360) * progress, false, stroke);
		}
		drawHint(canvas, tier >= 3 ? "Type the code: drag to pick a digit, B to enter" : "Circle the dial to unscrew, hold PULL, drag to join the wires");
	}
}
