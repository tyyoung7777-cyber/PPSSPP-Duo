package org.ppsspp.ppsspp.duo.games;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

// Touch helpers shared by the batch 3 bottom screens (van cutting, drug van slashing, exploding
// police vans, searching bodies, deed signing, quick trading).
final class CtwTouchKit3 {
	private CtwTouchKit3() {}

	// PSP button masks (DuoNative.CTRL_*). The game reads them as DS keys by position:
	// Circle = A, Cross = B, Triangle = X, Square = Y.
	static final int CROSS = 0x4000;
	static final int CIRCLE = 0x2000;
	static final int SQUARE = 0x8000;
	static final int TRIANGLE = 0x1000;
	static final int LTRIGGER = 0x100;
	static final int RTRIGGER = 0x200;
	static final int UP = 0x10;
	static final int RIGHT = 0x20;
	static final int DOWN = 0x40;
	static final int LEFT = 0x80;

	static final int TAP_MS = 100;

	// Pushes a direction out to the edge of the stick's square: the game removes a 0.25 dead zone
	// per axis, so a unit-circle vector is weak on the diagonals.
	static float[] square(float dx, float dy) {
		float m = Math.max(Math.abs(dx), Math.abs(dy));
		if (m < 1e-4f) {
			return new float[] {0, 0};
		}
		// Screen y grows down, the stick's y grows up.
		return new float[] {dx / m, -dy / m};
	}

	// A finger used like a trackpad: the stick points the way the finger moves, so a cursor (a
	// hand, a cutter) driven by the stick follows the finger. A short touch that barely moved is a
	// tap. When the finger rests, the stick goes back to centre after IDLE_MS.
	static final class Trackpad {
		static final long IDLE_MS = 90;
		static final float TAP_SLOP = 6;
		static final long TAP_TIME_MS = 300;
		static final float MIN_STEP = 0.6f;

		boolean down;
		float downX, downY, lastX, lastY;
		long downAt, lastMoveAt;
		boolean moved;
		boolean steering;

		void down(float x, float y, long now) {
			down = true;
			downX = lastX = x;
			downY = lastY = y;
			downAt = lastMoveAt = now;
			moved = false;
			steering = false;
		}

		// Returns the stick to send, or null when nothing changes.
		float[] move(float x, float y, long now) {
			if (!down) {
				return null;
			}
			float dx = x - lastX, dy = y - lastY;
			if (Math.abs(x - downX) > TAP_SLOP || Math.abs(y - downY) > TAP_SLOP) {
				moved = true;
			}
			if (Math.abs(dx) < MIN_STEP && Math.abs(dy) < MIN_STEP) {
				return null;
			}
			lastX = x;
			lastY = y;
			lastMoveAt = now;
			steering = true;
			return square(dx, dy);
		}

		// True if the touch was a tap.
		boolean up(long now) {
			boolean tap = down && !moved && now - downAt < TAP_TIME_MS;
			down = false;
			steering = false;
			return tap;
		}

		// Called every poll: true when the stick should go back to centre (finger resting).
		boolean idle(long now) {
			if (steering && now - lastMoveAt > IDLE_MS) {
				steering = false;
				return true;
			}
			return false;
		}
	}

	// An on-screen button that holds a PSP button while touched.
	static final class Button {
		final RectF rect;
		final int mask;
		final String label;
		boolean held;

		Button(float x0, float y0, float x1, float y1, int mask, String label) {
			rect = new RectF();
			rect.set(x0, y0, x1, y1);
			this.mask = mask;
			this.label = label;
		}

		boolean contains(float x, float y) {
			return x >= rect.left && x <= rect.right && y >= rect.top && y <= rect.bottom;
		}
	}

	static Button hit(Button[] buttons, float x, float y) {
		for (Button b : buttons) {
			if (b.contains(x, y)) {
				return b;
			}
		}
		return null;
	}

	static void drawButtons(Canvas canvas, Button[] buttons, Paint fill, Paint text) {
		for (Button b : buttons) {
			fill.setColor(b.held ? 0xE04CC38A : 0xB0202830);
			canvas.drawRoundRect(b.rect, 4, 4, fill);
			text.setTextSize(Math.min(10, (b.rect.bottom - b.rect.top) * 0.55f));
			canvas.drawText(b.label, (b.rect.left + b.rect.right) / 2, (b.rect.top + b.rect.bottom) / 2 + 3, text);
		}
	}

	static void drawHint(Canvas canvas, String s, Paint fill, Paint text) {
		text.setTextSize(9);
		float w = text.measureText(s);
		RectF r = new RectF();
		r.set(128 - w / 2 - 4, 3, 128 + w / 2 + 4, 16);
		fill.setColor(0xC0000000);
		canvas.drawRoundRect(r, 3, 3, fill);
		canvas.drawText(s, 128, 13, text);
	}
}
