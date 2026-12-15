package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

// Shared pieces for the Chinatown Wars mini-game screens: drawing the DS backgrounds, soft
// buttons, and turning finger motion into stick input. Everything is in DS pixels (256x192).
final class CtwTouchKit {
	private CtwTouchKit() {}

	static final Rect DS_RECT = new Rect(0, 0, 256, 192);

	static void drawBackgrounds(Canvas canvas, Bitmap[] bg, Paint paint, RectF dst) {
		dst.set(0, 0, 256, 192);
		boolean any = false;
		if (bg != null) {
			for (Bitmap b : bg) {
				if (b != null) {
					canvas.drawBitmap(b, DS_RECT, dst, paint);
					any = true;
				}
			}
		}
		if (!any) {
			canvas.drawColor(0xFF1E242C);
		}
	}

	// Pushes a direction out to the square's edge: the game drops 0.25 per axis and some detectors
	// want x*x + y*y > 0.8, which a unit vector misses on the diagonals.
	static float[] square(float dx, float dy) {
		float m = Math.max(Math.abs(dx), Math.abs(dy));
		if (m < 1e-4f) {
			return new float[] {0, 0};
		}
		return new float[] {dx / m, dy / m};
	}

	// A rectangular button drawn as a placeholder, in DS pixels.
	static final class SoftButton {
		final RectF box = new RectF();
		final String label;
		final int pspMask;
		final boolean hold;
		boolean down;

		SoftButton(float x0, float y0, float x1, float y1, String label, int pspMask, boolean hold) {
			box.set(x0, y0, x1, y1);
			this.label = label;
			this.pspMask = pspMask;
			this.hold = hold;
		}

		boolean contains(float x, float y) {
			return x >= box.left && x <= box.right && y >= box.top && y <= box.bottom;
		}

		// Returns true if the touch was taken.
		boolean onDown(CtwInput input, float x, float y) {
			if (!contains(x, y)) {
				return false;
			}
			down = true;
			if (hold) {
				input.setButton(pspMask, true);
			} else {
				input.tap(pspMask, 100);
			}
			return true;
		}

		void onUp(CtwInput input) {
			if (down && hold) {
				input.setButton(pspMask, false);
			}
			down = false;
		}

		void draw(Canvas canvas, Paint fill, Paint text) {
			fill.setColor(down ? 0xE03D9BE9 : 0xC0141A22);
			canvas.drawRoundRect(box, 4, 4, fill);
			text.setColor(Color.WHITE);
			text.setTextSize(9);
			text.setTextAlign(Paint.Align.CENTER);
			canvas.drawText(label, (box.left + box.right) / 2, (box.top + box.bottom) / 2 + 3, text);
		}
	}

	// Turns finger motion into a stick direction: the stick points the way the finger is moving,
	// and returns to centre when the finger stops or lifts. Used for the PSP mini-games played by
	// "moving the stick" (scratching, copying tattoo gestures).
	static final class MotionStick {
		private float lastX, lastY;
		private long lastMoveNs;
		private boolean active;
		private float smoothX, smoothY;
		// Below this distance per event the finger counts as resting.
		float minStep = 0.6f;

		void down(float x, float y) {
			lastX = x;
			lastY = y;
			smoothX = smoothY = 0;
			active = true;
			lastMoveNs = System.nanoTime();
		}

		// Returns the stick to send (x right, y up), or null to leave it as it is.
		float[] move(float x, float y) {
			if (!active) {
				return null;
			}
			float dx = x - lastX, dy = y - lastY;
			if (Math.abs(dx) < minStep && Math.abs(dy) < minStep) {
				return null;
			}
			lastX = x;
			lastY = y;
			lastMoveNs = System.nanoTime();
			// Light smoothing so jittery samples don't flip the direction.
			smoothX = smoothX * 0.4f + dx * 0.6f;
			smoothY = smoothY * 0.4f + dy * 0.6f;
			return square(smoothX, -smoothY);
		}

		// True once the finger has rested long enough that the stick should centre.
		boolean rested(long nowNs, long restNs) {
			return active && nowNs - lastMoveNs > restNs;
		}

		void up() {
			active = false;
		}
	}
}
