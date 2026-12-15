package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

// Bottom screens for nine Chinatown Wars PSP (ULUS10490 1.01) mini-games: winching, magnetic crane,
// car bomb fitting, bug planting, bomb planting, restart engine, engine sabotage, sinking car and the
// lift/gate smash. Rough first versions: the DS art plus placeholder controls, with touch turned into
// the inputs the PSP app reads (see agents/minigames_4/NOTES.md for the addresses).
final class CtwBatch4Screens {
	private CtwBatch4Screens() {}

	// PSP button masks (DuoNative.CTRL_*).
	static final int UP = 0x10, RIGHT = 0x20, DOWN = 0x40, LEFT = 0x80;
	static final int L_TRIGGER = 0x100, R_TRIGGER = 0x200;
	static final int TRIANGLE = 0x1000, CIRCLE = 0x2000, CROSS = 0x4000, SQUARE = 0x8000;

	static CtwScreen[] all() {
		return new CtwScreen[] {
			new WinchingScreen(), new MagneticCraneScreen(), new CarBombFittingScreen(), new BugPlantingScreen(),
			new BombPlantingScreen(), new RestartEngineScreen(), new EngineSabotageScreen(), new SinkingCarScreen(),
			new LiftGateSmashScreen(),
		};
	}

	// A touch control in DS pixels.
	static final class Pad {
		static final int TAP = 0;
		static final int HOLD = 1;

		final RectF box;
		final int mask;
		final int mode;
		final String label;
		boolean down;

		Pad(float x0, float y0, float x1, float y1, int mask, int mode, String label) {
			box = new RectF();
			box.set(x0, y0, x1, y1);
			this.mask = mask;
			this.mode = mode;
			this.label = label;
		}

		boolean contains(float x, float y) {
			return x >= box.left && x < box.right && y >= box.top && y < box.bottom;
		}
	}

	// Shared behaviour: DS art, a set of buttons, and optionally a "stylus" area where the stick
	// points from a centre towards the finger (the PSP versions of these mini-games move a virtual
	// stylus with the stick: centre + stick * 10 px).
	abstract static class PadScreen extends CtwScreen {
		final Pad[] pads;
		// Stylus area (DS pixels) and the point the stick is measured from; null for none.
		final RectF stylusArea;
		final float centerX, centerY;
		// Stylus as a tap: a touch pushes the stick towards where it landed until the finger lifts,
		// without following the finger.
		final boolean stylusPulse;

		private Pad active;
		private boolean steering;
		final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
		final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
		final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final Rect src = new Rect(0, 0, 256, 192);
		private final RectF dst = new RectF();

		PadScreen(Pad[] pads, RectF stylusArea, float cx, float cy, boolean stylusPulse) {
			this.pads = pads;
			this.stylusArea = stylusArea;
			this.centerX = cx;
			this.centerY = cy;
			this.stylusPulse = stylusPulse;
			stroke.setStyle(Paint.Style.STROKE);
			text.setTextAlign(Paint.Align.CENTER);
			dst.set(0, 0, 256, 192);
		}

		static RectF rect(float x0, float y0, float x1, float y1) {
			RectF r = new RectF();
			r.set(x0, y0, x1, y1);
			return r;
		}

		@Override
		void onState(byte[] app) {
		}

		@Override
		void draw(Canvas canvas, Bitmap[] bg) {
			fill.setColor(0xFF1E242C);
			canvas.drawRect(dst, fill);
			if (bg != null) {
				for (Bitmap b : bg) {
					if (b != null) {
						canvas.drawBitmap(b, src, dst, fill);
					}
				}
			}
			for (Pad p : pads) {
				fill.setColor(p.down ? 0xC04CC38A : 0x90000000);
				canvas.drawRoundRect(p.box, 6, 6, fill);
				stroke.setColor(0xE0FFFFFF);
				stroke.setStrokeWidth(1.5f);
				canvas.drawRoundRect(p.box, 6, 6, stroke);
				text.setColor(0xFFFFFFFF);
				text.setTextSize(Math.min(12, p.box.bottom - p.box.top - 4));
				canvas.drawText(p.label, (p.box.left + p.box.right) / 2, (p.box.top + p.box.bottom) / 2 + 4, text);
			}
			if (stylusArea != null) {
				stroke.setColor(steering ? 0xFF4CC38A : 0x80FFFFFF);
				stroke.setStrokeWidth(1.5f);
				canvas.drawCircle(centerX, centerY, 6, stroke);
			}
		}

		@Override
		void onTouch(int action, float x, float y) {
			switch (action) {
			case TOUCH_DOWN:
				for (Pad p : pads) {
					if (p.contains(x, y)) {
						active = p;
						if (p.mode == Pad.TAP) {
							input.tap(p.mask, 100);
						} else {
							p.down = true;
							input.setButton(p.mask, true);
						}
						return;
					}
				}
				if (stylusArea != null && x >= stylusArea.left && x < stylusArea.right && y >= stylusArea.top && y < stylusArea.bottom) {
					steering = true;
					steer(x, y);
				}
				break;
			case TOUCH_MOVE:
				if (steering && !stylusPulse) {
					steer(x, y);
				} else if (active != null && active.mode == Pad.HOLD && !active.contains(x, y)) {
					release();
				}
				break;
			case TOUCH_UP:
				release();
				break;
			default:
				break;
			}
		}

		private void release() {
			if (active != null && active.mode == Pad.HOLD) {
				active.down = false;
				input.setButton(active.mask, false);
			}
			active = null;
			if (steering) {
				steering = false;
				input.setStick(0, 0);
			}
		}

		// Full deflection towards the finger, pushed out to the square's edge so the game's 0.25
		// per-axis dead zone keeps the direction.
		void steer(float x, float y) {
			float dx = x - centerX, dy = y - centerY;
			float m = Math.max(Math.abs(dx), Math.abs(dy));
			if (m < 0.5f) {
				input.setStick(0, 0);
				return;
			}
			input.setStick(dx / m, -dy / m);
		}

		@Override
		void reset() {
			for (Pad p : pads) {
				p.down = false;
			}
			active = null;
			steering = false;
			input.releaseAll();
		}
	}

	// D-pad in the bottom-left corner and a B (Cross) button in the bottom-right, the controls the
	// PSP versions of several mini-games read. Tapping sends one press.
	static Pad[] dpad(boolean withB) {
		Pad up = new Pad(30, 120, 56, 142, UP, Pad.TAP, "^");
		Pad down = new Pad(30, 166, 56, 188, DOWN, Pad.TAP, "v");
		Pad left = new Pad(4, 143, 30, 165, LEFT, Pad.TAP, "<");
		Pad right = new Pad(56, 143, 82, 165, RIGHT, Pad.TAP, ">");
		if (!withB) {
			return new Pad[] {up, down, left, right};
		}
		Pad b = new Pad(206, 150, 252, 188, CROSS, Pad.TAP, "B");
		return new Pad[] {up, down, left, right, b};
	}

	// Winching (type 72): the PSP app turns the stick into a stylus at (123, 96) + stick * 10 px and
	// runs the DS handle logic on it, so drawing circles around the drum turns the winch.
	static final class WinchingScreen extends PadScreen {
		WinchingScreen() {
			super(new Pad[0], rect(0, 0, 256, 192), 123, 96, false);
		}

		@Override
		int appType() {
			return 72;
		}

		@Override
		int vtable() {
			return 0x08BB4110;
		}

		@Override
		int appSize() {
			return 0x130;
		}

		@Override
		String[] backgrounds() {
			return new String[] {"winch_background"};
		}

		@Override
		String palette() {
			return "WinchScreenPaletteBg.pal";
		}
	}

	// Sinking car (type 80): same virtual stylus as winching, centre (357, 204) in the app's own
	// coordinates. The DS version smashes the window with taps, so each tap pushes the stick once.
	static final class SinkingCarScreen extends PadScreen {
		SinkingCarScreen() {
			super(new Pad[0], rect(0, 0, 256, 192), 128, 96, true);
		}

		@Override
		int appType() {
			return 80;
		}

		@Override
		int vtable() {
			return 0x08BB8ED8;
		}

		@Override
		int appSize() {
			return 0x148;
		}

		@Override
		String[] backgrounds() {
			// 4bpp layers: their screen headers have bit 15 set in the height (0x8020).
			return new String[] {"Seabg", "sinkingcar"};
		}

		@Override
		String palette() {
			return "SinkingCarPaletteBg.pal";
		}
	}

	// Restart engine (type 77): reads the stick (virtual stylus, centre unknown) and B (action 43).
	static final class RestartEngineScreen extends PadScreen {
		RestartEngineScreen() {
			super(new Pad[] {new Pad(206, 150, 252, 188, CROSS, Pad.TAP, "B")}, rect(0, 0, 200, 192), 128, 96, false);
		}

		@Override
		int appType() {
			return 77;
		}

		@Override
		int vtable() {
			return 0x08BB42E8;
		}

		@Override
		int appSize() {
			return 0x2A0;
		}

		@Override
		String[] backgrounds() {
			return new String[] {"RestartEngineBG1"};
		}

		@Override
		String palette() {
			return "RestartBottomScreenPaletteBg.pal";
		}
	}

	// Magnetic crane (type 69): Y (Square, action 45) pressed toggles the magnet; A and B (Circle,
	// Cross, actions 44/47) held move it; the PSP text has the d-pad turn it. The DS art has a
	// joystick on the left and ON/OFF buttons on the right.
	static final class MagneticCraneScreen extends PadScreen {
		MagneticCraneScreen() {
			super(new Pad[] {
				new Pad(40, 40, 92, 66, CROSS, Pad.HOLD, "^"),
				new Pad(40, 110, 92, 136, CIRCLE, Pad.HOLD, "v"),
				new Pad(14, 66, 40, 110, LEFT, Pad.HOLD, "<"),
				new Pad(92, 66, 118, 110, RIGHT, Pad.HOLD, ">"),
				new Pad(158, 60, 188, 88, SQUARE, Pad.TAP, "ON"),
				new Pad(194, 60, 224, 88, SQUARE, Pad.TAP, "OFF"),
			}, null, 0, 0, false);
		}

		@Override
		int appType() {
			return 69;
		}

		@Override
		int vtable() {
			return 0x08BB4A90;
		}

		@Override
		int appSize() {
			return 0x164;
		}

		@Override
		String[] backgrounds() {
			return new String[] {"cranebackground"};
		}

		@Override
		String palette() {
			return "MagneticCranePaletteBg.pal";
		}
	}

	// Bomb planting (type 75): a grid cursor (index P+0x144, sizes P+0x109/P+0x10A) moved with the
	// d-pad (actions 39-42) and B (action 43) to place.
	static final class BombPlantingScreen extends PadScreen {
		int cursor;

		BombPlantingScreen() {
			super(dpad(true), null, 0, 0, false);
		}

		@Override
		int appType() {
			return 75;
		}

		@Override
		int vtable() {
			return 0x08BB4378;
		}

		@Override
		int appSize() {
			return 0x1AC;
		}

		@Override
		String[] backgrounds() {
			return new String[] {"bomb_background2"};
		}

		@Override
		String palette() {
			return "BombPlantingPaletteBg.pal";
		}

		@Override
		void onState(byte[] app) {
			cursor = app[0x144] & 0xFF;
		}
	}

	// Bug planting (type 79): a 7-state sequence with up (three checks), down and B (actions 39, 40, 43).
	static final class BugPlantingScreen extends PadScreen {
		BugPlantingScreen() {
			super(dpad(true), null, 0, 0, false);
		}

		@Override
		int appType() {
			return 79;
		}

		@Override
		int vtable() {
			return 0x08BB3E20;
		}

		@Override
		int appSize() {
			return 0x114;
		}

		@Override
		String[] backgrounds() {
			return new String[] {"BugPlantingBG"};
		}

		@Override
		String palette() {
			return "BugScreenPaletteBg.pal";
		}
	}

	// Engine sabotage (type 81): d-pad presses only (actions 39-42).
	static final class EngineSabotageScreen extends PadScreen {
		EngineSabotageScreen() {
			super(dpad(false), null, 0, 0, false);
		}

		@Override
		int appType() {
			return 81;
		}

		@Override
		int vtable() {
			return 0x08BB64B8;
		}

		@Override
		int appSize() {
			return 0x308;
		}

		@Override
		String[] backgrounds() {
			return new String[] {"EngineSabotageBG"};
		}

		@Override
		String palette() {
			return "SabotageBackgroundPalette.pal";
		}
	}

	// Car bomb fitting (type 78): the app reads no input itself (unverified how it's played on PSP);
	// a big B button covers the screen.
	static final class CarBombFittingScreen extends PadScreen {
		CarBombFittingScreen() {
			super(new Pad[] {new Pad(0, 0, 256, 192, CROSS, Pad.TAP, "")}, null, 0, 0, false);
		}

		@Override
		int appType() {
			return 78;
		}

		@Override
		int vtable() {
			return 0x08BB45F8;
		}

		@Override
		int appSize() {
			return 0x118;
		}

		@Override
		String[] backgrounds() {
			return new String[] {"carBombBG"};
		}

		@Override
		String palette() {
			return "CarbomBottomScreenPaletteBg.pal";
		}
	}

	// Lift/gate smash (type 64): the app reads no input itself; the DS lift has a button to touch.
	// The whole screen sends B for now.
	static final class LiftGateSmashScreen extends PadScreen {
		LiftGateSmashScreen() {
			super(new Pad[] {new Pad(0, 0, 256, 192, CROSS, Pad.TAP, "")}, null, 0, 0, false);
		}

		@Override
		int appType() {
			return 64;
		}

		@Override
		int vtable() {
			return 0x08BB3468;
		}

		@Override
		int appSize() {
			return 0x130;
		}

		@Override
		String[] backgrounds() {
			return new String[] {"liftbackground"};
		}

		@Override
		String palette() {
			return "LiftSmashBGPalette.pal";
		}
	}
}
