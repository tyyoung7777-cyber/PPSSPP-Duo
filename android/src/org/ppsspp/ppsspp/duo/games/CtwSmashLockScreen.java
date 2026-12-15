package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;

import org.ppsspp.ppsspp.duo.DuoNative;

// Smash electronic lock (PSP smashelectroniclockapp, app type 71; DS ov165): smash the keypad
// (layers smalock_dial1..4 show it breaking).
// PSP: a stroke is armed when the stick passes 0.8 (0x08BB3224, direction kept in P+0x138/+0x13C,
// armed flag P+0x140); Triangle and Circle are read too (actions 50/51). Here: swipes on the keypad
// flick the stick in the swipe's direction, and X / A buttons give Triangle / Circle.
// Unverified on a device: the exact stroke rule and what Triangle/Circle do.
final class CtwSmashLockScreen extends CtwPadScreen {
	static final int TYPE = 71;
	static final int VTABLE = 0x08BB6270;

	int damage;  // which keypad layer to show (1..4), from how far the lock is broken

	CtwSmashLockScreen() {
		pads.add(new Pad(new RectF(112, 24, 214, 166), 24, 0));
		buttons.add(new Button(new RectF(20, 120, 62, 160), DuoNative.CTRL_TRIANGLE, "X"));
		buttons.add(new Button(new RectF(66, 120, 108, 160), DuoNative.CTRL_CIRCLE, "A"));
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
		return 0x348;
	}

	@Override
	String[] backgrounds() {
		return new String[] {"SmashingLock", "smalock_dial1", "smalock_dial2", "smalock_dial3", "smalock_dial4"};
	}

	@Override
	String palette() {
		return "ElectronicBottomPaletteBg.pal";
	}

	@Override
	void onState(byte[] app) {
		damage = 1;
	}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		drawBackgrounds(canvas, bg, 0, Math.max(1, Math.min(4, damage)));
		drawControls(canvas);
		drawHint(canvas, "Swipe across the keypad to smash it");
	}
}
