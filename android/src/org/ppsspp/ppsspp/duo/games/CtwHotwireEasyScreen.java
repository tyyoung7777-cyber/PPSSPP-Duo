package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import org.ppsspp.ppsspp.duo.DuoNative;

// Hotwiring (app type 56), the DS touch version on the bottom screen.
//
// The PSP version plays it with Cross (put the screwdriver in the lock) and the analog stick (turn
// it); its DS touch handlers are still in the class but empty, so touches become those inputs and
// the game's own logic decides the outcome. Geometry is the DS version's (ov148).
//
// App object (P), from the PSP code:
//   P+0xF8            stage: 0 put in the screwdriver, 1 insert animation, 2+ turning
//   P+0x374           tier: 1 easy, 2 medium, 3 hard
//   P+0x3A0           direction to turn: 1 clockwise, 2 counter-clockwise (as seen on screen)
//   P+0x3E0 (float)   progress of the current turn, 0..1
// The detector counts a frame when the stick turned the right way and x*x + y*y > 0.8 after a 0.25
// dead zone per axis, so the stick is pushed to the square's edge, not the circle's.
final class CtwHotwireEasyScreen extends CtwScreen {
	static final int TYPE = 56;
	static final int VTABLE = 0x08BB8BA0;

	// Screwdriver sprite: top-left at rest, grab box relative to it, tip relative to it.
	static final float DRIVER_REST_X = 128, DRIVER_REST_Y = 94;
	static final float GRAB_X0 = 57, GRAB_X1 = 115, GRAB_Y0 = 9, GRAB_Y1 = 52;
	static final float TIP_DX = 14, TIP_DY = 70;
	static final float DRIVER_MAX_X = 128, DRIVER_MAX_Y = 109;
	// The lock: anything entering this box puts the screwdriver in.
	static final float LOCK_X0 = 76, LOCK_X1 = 114, LOCK_Y0 = 70, LOCK_Y1 = 97;
	// Turning is measured around this point, for touches 1..100 px away.
	static final float TURN_X = 137, TURN_Y = 101;
	static final float TURN_MIN = 1, TURN_MAX = 100;

	private static final String[] TIER_ART = {"hw_easy", "hw_medium", "hw_hard"};

	private boolean hasState;
	private int stage;
	private int tier;
	private int direction;
	private float progress;

	private boolean dragging;
	private boolean inserted;  // we pressed Cross and wait for the game to start the animation
	private long insertedAt;
	private float driverX = DRIVER_REST_X, driverY = DRIVER_REST_Y;
	private float grabX, grabY, downX, downY;
	private boolean turning;
	private float keyAngle;  // what the finger turned so far, for the picture (radians, ccw +)
	private float lastFingerAngle;
	private float arrowSpin;

	private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
	private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final RectF tmp = new RectF();

	CtwHotwireEasyScreen() {
		stroke.setStyle(Paint.Style.STROKE);
		text.setColor(Color.WHITE);
		text.setTextAlign(Paint.Align.CENTER);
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
		return TIER_ART;
	}

	@Override
	String palette() {
		return "mini_BottomScreenPalette.pal";
	}

	@Override
	void onState(byte[] app) {
		int newStage = u32(app, 0xF8);
		if (hasState && newStage != stage) {
			// The game moved on: the insert went through, or a turn finished.
			inserted = false;
			turning = false;
			input.setStick(0, 0);
		}
		if (newStage == 0 && inserted && System.nanoTime() - insertedAt > 1_000_000_000L) {
			// The game didn't take the press: give the screwdriver back.
			inserted = false;
			driverX = DRIVER_REST_X;
			driverY = DRIVER_REST_Y;
		}
		hasState = true;
		stage = newStage;
		tier = u32(app, 0x374);
		direction = u32(app, 0x3A0);
		progress = f32(app, 0x3E0);
	}

	@Override
	void reset() {
		hasState = false;
		dragging = false;
		inserted = false;
		turning = false;
		driverX = DRIVER_REST_X;
		driverY = DRIVER_REST_Y;
		keyAngle = 0;
		if (input != null) {
			input.releaseAll();
		}
	}

	boolean isEasy() {
		return hasState && tier <= 1;
	}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		int art = tier >= 3 ? 2 : tier == 2 ? 1 : 0;
		if (bg != null && bg[art] != null) {
			tmp.set(0, 0, 256, 192);
			canvas.drawBitmap(bg[art], null, tmp, bitmapPaint);
		}
		if (!hasState) {
			return;
		}
		if (!isEasy()) {
			label(canvas, "Use the buttons for this hotwiring", 96);
			return;
		}
		boolean turnStage = stage >= 2;
		if (stage == 0 && !inserted) {
			if (dragging) {
				stroke.setStrokeWidth(1.5f);
				stroke.setColor(0xFFE3433B);
				tmp.set(LOCK_X0 + 5, LOCK_Y0 + 5, LOCK_X1 - 5, LOCK_Y1 - 5);
				canvas.drawRoundRect(tmp, 6, 6, stroke);
			}
			drawDriver(canvas, driverX, driverY);
		} else {
			drawInsertedDriver(canvas);
			if (turnStage) {
				drawProgressAndArrow(canvas);
			}
		}
		String hint = !turnStage ? "Drag the screwdriver into the ignition lock"
				: direction == 1 ? "Turn it: draw circles clockwise" : "Turn it: draw circles anticlockwise";
		label(canvas, hint, 14);
	}

	private void label(Canvas canvas, String s, float baseline) {
		text.setTextSize(8);
		float w = text.measureText(s);
		tmp.set(128 - w / 2 - 3, baseline - 8, 128 + w / 2 + 3, baseline + 3);
		fill.setColor(0xC0000000);
		canvas.drawRoundRect(tmp, 2.5f, 2.5f, fill);
		canvas.drawText(s, 128, baseline, text);
	}

	// Placeholder screwdriver at sprite position (x, y): handle in the grab box, shaft down-left to
	// the tip.
	private void drawDriver(Canvas canvas, float x, float y) {
		float hx = x + (GRAB_X0 + GRAB_X1) / 2, hy = y + (GRAB_Y0 + GRAB_Y1) / 2;
		stroke.setColor(0xFFB8C0C8);
		stroke.setStrokeWidth(4);
		canvas.drawLine(x + TIP_DX, y + TIP_DY, hx, hy, stroke);
		canvas.save();
		canvas.translate(hx, hy);
		canvas.rotate(-58);
		fill.setColor(0xFFD8343A);
		tmp.set(-9, -26, 9, 18);
		canvas.drawRoundRect(tmp, 6, 6, fill);
		fill.setColor(0xFF8E1E22);
		tmp.set(-9, -12, 9, -8);
		canvas.drawRect(tmp, fill);
		canvas.restore();
	}

	// The handle seen end-on at the turning point, turned by the finger's angle.
	private void drawInsertedDriver(Canvas canvas) {
		stroke.setColor(0xFFB8C0C8);
		stroke.setStrokeWidth(4);
		canvas.drawLine((LOCK_X0 + LOCK_X1) / 2, (LOCK_Y0 + LOCK_Y1) / 2, TURN_X, TURN_Y, stroke);
		canvas.save();
		canvas.translate(TURN_X, TURN_Y);
		canvas.rotate((float)-Math.toDegrees(keyAngle));
		fill.setColor(0xFFD8343A);
		canvas.drawCircle(0, 0, 16, fill);
		stroke.setColor(0xFF8E1E22);
		stroke.setStrokeWidth(4);
		canvas.drawLine(-13, 0, 13, 0, stroke);
		canvas.restore();
	}

	// Progress of this turn as a ring, and an arrow going round the way to turn.
	private void drawProgressAndArrow(Canvas canvas) {
		float r = 30;
		boolean ccw = direction != 1;
		tmp.set(TURN_X - r, TURN_Y - r, TURN_X + r, TURN_Y + r);
		stroke.setStrokeWidth(4);
		stroke.setColor(0x60FFFFFF);
		canvas.drawCircle(TURN_X, TURN_Y, r, stroke);
		float p = Math.max(0, Math.min(1, progress));
		if (p > 0) {
			stroke.setColor(0xFF4CC38A);
			canvas.drawArc(tmp, -90, (ccw ? -360 : 360) * p, false, stroke);
		}
		if (!turning) {
			arrowSpin += ccw ? -6 : 6;
			canvas.save();
			canvas.translate(TURN_X, TURN_Y);
			canvas.rotate(arrowSpin);
			stroke.setColor(0xE0FFFFFF);
			stroke.setStrokeWidth(3);
			tmp.set(-r - 8, -r - 8, r + 8, r + 8);
			canvas.drawArc(tmp, 0, ccw ? -70 : 70, false, stroke);
			canvas.restore();
		}
	}

	@Override
	void onTouch(int action, float x, float y) {
		if (!isEasy()) {
			return;
		}
		switch (action) {
		case TOUCH_DOWN:
			touchDown(x, y);
			break;
		case TOUCH_MOVE:
			touchMove(x, y);
			break;
		default:
			touchUp();
			break;
		}
	}

	private void touchDown(float x, float y) {
		if (stage == 0 && !inserted) {
			if (x > driverX + GRAB_X0 && x < driverX + GRAB_X1 && y > driverY + GRAB_Y0 && y < driverY + GRAB_Y1) {
				dragging = true;
				grabX = driverX;
				grabY = driverY;
				downX = x;
				downY = y;
			}
		} else if (stage >= 2) {
			float d = dist(x, y, TURN_X, TURN_Y);
			if (d >= TURN_MIN && d <= TURN_MAX) {
				turning = true;
				lastFingerAngle = angle(x, y);
				steer(x, y);
			}
		}
	}

	private void touchMove(float x, float y) {
		if (dragging) {
			driverX = clamp(grabX + x - downX, 0, DRIVER_MAX_X);
			driverY = clamp(grabY + y - downY, 0, DRIVER_MAX_Y);
			float tipX = driverX + TIP_DX, tipY = driverY + TIP_DY;
			if (inLock(x, y) || inLock(tipX, tipY)) {
				dragging = false;
				inserted = true;
				insertedAt = System.nanoTime();
				input.tap(DuoNative.CTRL_CROSS, 100);
			}
		} else if (turning) {
			float d = dist(x, y, TURN_X, TURN_Y);
			if (d < TURN_MIN || d > TURN_MAX) {
				input.setStick(0, 0);
				return;
			}
			float a = angle(x, y);
			float delta = a - lastFingerAngle;
			if (delta > Math.PI) {
				delta -= (float)(2 * Math.PI);
			} else if (delta < -Math.PI) {
				delta += (float)(2 * Math.PI);
			}
			lastFingerAngle = a;
			keyAngle += delta;
			steer(x, y);
		}
	}

	private void touchUp() {
		if (dragging) {
			dragging = false;
			driverX = DRIVER_REST_X;
			driverY = DRIVER_REST_Y;
		}
		if (turning) {
			turning = false;
			input.setStick(0, 0);
		}
	}

	// The stick points the way the finger is from the turning point, pushed out to the square's edge.
	private void steer(float x, float y) {
		float dx = x - TURN_X, dy = y - TURN_Y;
		float m = Math.max(Math.abs(dx), Math.abs(dy));
		if (m < 0.001f) {
			input.setStick(0, 0);
			return;
		}
		input.setStick(dx / m, -dy / m);
	}

	private static boolean inLock(float x, float y) {
		return x > LOCK_X0 && x < LOCK_X1 && y > LOCK_Y0 && y < LOCK_Y1;
	}

	// Counter-clockwise positive, as seen on screen (screen y grows down).
	private static float angle(float x, float y) {
		return (float)Math.atan2(-(y - TURN_Y), x - TURN_X);
	}

	private static float clamp(float v, float lo, float hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	private static float dist(float ax, float ay, float bx, float by) {
		float dx = ax - bx, dy = ay - by;
		return (float)Math.sqrt(dx * dx + dy * dy);
	}
}
