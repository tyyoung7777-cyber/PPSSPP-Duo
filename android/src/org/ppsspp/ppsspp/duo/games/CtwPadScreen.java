package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.List;

// Building blocks for touch mini-games whose PSP version is played with the stick and buttons:
// the DS art underneath, touch regions that drive the stick, and on-screen buttons. Everything is
// in DS pixels (256x192).
abstract class CtwPadScreen extends CtwScreen {
	// The detector-friendly stick: pushed out to the square's edge (the game removes a 0.25 dead
	// zone per axis, so a round stick loses its diagonals).
	static float[] square(float dx, float dy) {
		float m = Math.max(Math.abs(dx), Math.abs(dy));
		if (m < 0.001f) {
			return new float[] {0, 0};
		}
		return new float[] {dx / m, -dy / m};
	}

	// A circle the finger turns around: the stick points from the centre to the finger.
	static final class Dial {
		final float cx, cy, rMin, rMax;
		final int holdMask;  // a button held while turning (0 = none)
		float angle;         // accumulated, radians, counter-clockwise positive (for drawing)
		float lastA;
		boolean active;

		Dial(float cx, float cy, float rMin, float rMax, int holdMask) {
			this.cx = cx;
			this.cy = cy;
			this.rMin = rMin;
			this.rMax = rMax;
			this.holdMask = holdMask;
		}

		boolean contains(float x, float y) {
			float d = (float)Math.hypot(x - cx, y - cy);
			return d >= rMin && d <= rMax;
		}
	}

	// A drag pad: the stick points from where the finger went down to where it is now; full
	// deflection after `range` px.
	static final class Pad {
		final RectF area;
		final float range;
		final int holdMask;  // held while the finger is down (0 = none)
		float downX, downY;
		boolean active;

		Pad(RectF area, float range, int holdMask) {
			this.area = area;
			this.range = range;
			this.holdMask = holdMask;
		}
	}

	// An on-screen button: held while touched.
	static final class Button {
		final RectF area;
		final int mask;
		final String label;
		boolean down;

		Button(RectF area, int mask, String label) {
			this.area = area;
			this.mask = mask;
			this.label = label;
		}
	}

	final List<Dial> dials = new ArrayList<>();
	final List<Pad> pads = new ArrayList<>();
	final List<Button> buttons = new ArrayList<>();
	private Object grabbed;
	private float startX, startY;
	private long startT;
	// A quick flick in a pad (down to up in under 0.3 s, over 30 px: the DS "swipe across a wire")
	// taps this mask (0 = off). Slow drags only steer.
	int swipeMask;

	final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
	final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
	final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG);
	private final Rect src = new Rect(0, 0, 256, 192);
	private final RectF full = new RectF();
	final RectF tmp = new RectF();

	CtwPadScreen() {
		stroke.setStyle(Paint.Style.STROKE);
		text.setTextAlign(Paint.Align.CENTER);
		full.set(0, 0, 256, 192);
	}

	void drawBackgrounds(Canvas canvas, Bitmap[] bg, int... layers) {
		fill.setColor(0xFF1E242C);
		canvas.drawRect(full, fill);
		if (bg == null) {
			return;
		}
		for (int i : layers) {
			if (i >= 0 && i < bg.length && bg[i] != null) {
				canvas.drawBitmap(bg[i], src, full, bmp);
			}
		}
	}

	void drawControls(Canvas canvas) {
		for (Dial d : dials) {
			stroke.setStrokeWidth(1.5f);
			stroke.setColor(d.active ? 0xFF4CC38A : 0x90FFFFFF);
			canvas.drawCircle(d.cx, d.cy, d.rMax, stroke);
			canvas.save();
			canvas.translate(d.cx, d.cy);
			canvas.rotate((float)-Math.toDegrees(d.angle));
			fill.setColor(0xFFD8343A);
			canvas.drawCircle(0, 0, Math.max(6, d.rMin + 4), fill);
			stroke.setColor(0xFFFFFFFF);
			stroke.setStrokeWidth(2);
			canvas.drawLine(0, 0, Math.max(6, d.rMin + 4), 0, stroke);
			canvas.restore();
		}
		for (Pad p : pads) {
			stroke.setStrokeWidth(1);
			stroke.setColor(p.active ? 0xC04CC38A : 0x50FFFFFF);
			canvas.drawRoundRect(p.area, 6, 6, stroke);
		}
		for (Button b : buttons) {
			fill.setColor(b.down ? 0xE04CC38A : 0xC0202830);
			canvas.drawRoundRect(b.area, 5, 5, fill);
			stroke.setStrokeWidth(1);
			stroke.setColor(0xFFFFFFFF);
			canvas.drawRoundRect(b.area, 5, 5, stroke);
			text.setTextSize(Math.min(10, b.area.height() * 0.55f));
			text.setColor(0xFFFFFFFF);
			canvas.drawText(b.label, b.area.centerX(), b.area.centerY() + text.getTextSize() * 0.35f, text);
		}
	}

	void drawHint(Canvas canvas, String s) {
		if (s == null || s.isEmpty()) {
			return;
		}
		text.setTextSize(8);
		float w = text.measureText(s);
		tmp.set(128 - w / 2 - 4, 3, 128 + w / 2 + 4, 15);
		fill.setColor(0xC0000000);
		canvas.drawRoundRect(tmp, 3, 3, fill);
		text.setColor(0xFFFFFFFF);
		canvas.drawText(s, 128, 12, text);
	}

	@Override
	void onTouch(int action, float x, float y) {
		long now = System.nanoTime();
		switch (action) {
		case TOUCH_DOWN:
			grabbed = null;
			startX = x;
			startY = y;
			startT = now;
			for (Button b : buttons) {
				if (b.area.contains(x, y)) {
					grabbed = b;
					b.down = true;
					input.setButton(b.mask, true);
					break;
				}
			}
			if (grabbed == null) {
				for (Dial d : dials) {
					if (d.contains(x, y)) {
						grabbed = d;
						d.active = true;
						d.lastA = (float)Math.atan2(-(y - d.cy), x - d.cx);
						if (d.holdMask != 0) {
							input.setButton(d.holdMask, true);
						}
						steerDial(d, x, y);
						break;
					}
				}
			}
			if (grabbed == null) {
				for (Pad p : pads) {
					if (p.area.contains(x, y)) {
						grabbed = p;
						p.active = true;
						p.downX = x;
						p.downY = y;
						if (p.holdMask != 0) {
							input.setButton(p.holdMask, true);
						}
						break;
					}
				}
			}
			break;
		case TOUCH_MOVE:
			if (grabbed instanceof Dial) {
				steerDial((Dial)grabbed, x, y);
			} else if (grabbed instanceof Pad) {
				Pad p = (Pad)grabbed;
				float dx = (x - p.downX) / p.range, dy = (y - p.downY) / p.range;
				float m = Math.max(Math.abs(dx), Math.abs(dy));
				if (m < 0.15f) {
					input.setStick(0, 0);
				} else {
					float[] s = square(dx, dy);
					float k = Math.min(1, m);
					input.setStick(s[0] * k, s[1] * k);
				}
			}
			break;
		case TOUCH_UP: {
			boolean flick = grabbed instanceof Pad && swipeMask != 0 && now - startT < 300_000_000L && Math.hypot(x - startX, y - startY) > 30;
			release();
			if (flick) {
				input.tap(swipeMask, 120);
			}
			break;
		}
		default:
			break;
		}
	}

	private void steerDial(Dial d, float x, float y) {
		float dx = x - d.cx, dy = y - d.cy;
		if (Math.hypot(dx, dy) < Math.max(1, d.rMin)) {
			input.setStick(0, 0);
			return;
		}
		float a = (float)Math.atan2(-dy, dx);
		float delta = a - d.lastA;
		if (delta > Math.PI) {
			delta -= (float)(2 * Math.PI);
		} else if (delta < -Math.PI) {
			delta += (float)(2 * Math.PI);
		}
		d.lastA = a;
		d.angle += delta;
		float[] s = square(dx, dy);
		input.setStick(s[0], s[1]);
	}

	void release() {
		if (grabbed instanceof Button) {
			Button b = (Button)grabbed;
			b.down = false;
			input.setButton(b.mask, false);
		} else if (grabbed instanceof Dial) {
			Dial d = (Dial)grabbed;
			d.active = false;
			if (d.holdMask != 0) {
				input.setButton(d.holdMask, false);
			}
			input.setStick(0, 0);
		} else if (grabbed instanceof Pad) {
			Pad p = (Pad)grabbed;
			p.active = false;
			if (p.holdMask != 0) {
				input.setButton(p.holdMask, false);
			}
			input.setStick(0, 0);
		}
		grabbed = null;
	}

	@Override
	void reset() {
		release();
		for (Button b : buttons) {
			b.down = false;
		}
		for (Dial d : dials) {
			d.active = false;
			d.angle = 0;
		}
		for (Pad p : pads) {
			p.active = false;
		}
		if (input != null) {
			input.releaseAll();
		}
	}
}
