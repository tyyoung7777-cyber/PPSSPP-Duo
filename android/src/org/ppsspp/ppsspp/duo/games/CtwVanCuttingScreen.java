package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;

// Van cutting (vancuttingapp, type 66). DS: trace round the van door with the cutter. PSP: "Use
// {ff31} to cut around the edge of the door to remove it" - the stick steers the cutter (reads at
// 0x08BB43A4 / 0x08BB43B0 in 0x08BB428C), no buttons. Touch: trace the door edge; the stick points
// the way the finger moves, so the cutter follows the trace.
final class CtwVanCuttingScreen extends CtwBatch3Screen {
	static final int TYPE = 66;
	static final int VTABLE = 0x08BB51F8;

	private final CtwTouchKit3.Trackpad pad = new CtwTouchKit3.Trackpad();
	private final float[] trail = new float[256];
	private int trailCount;

	@Override int appType() { return TYPE; }
	@Override int vtable() { return VTABLE; }
	@Override int appSize() { return 0x2EC; }
	@Override String[] backgrounds() { return new String[] {"van_cutting_background", "van"}; }
	@Override String palette() { return "VanScreenBackgroundPalette.pal"; }

	@Override
	void idle() {
		if (pad.idle(now())) {
			input.setStick(0, 0);
		}
	}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		drawBackgrounds(canvas, bg);
		stroke.setColor(0xFFFFB030);
		stroke.setStrokeWidth(2);
		for (int i = 0; i + 3 < trailCount; i += 2) {
			canvas.drawLine(trail[i], trail[i + 1], trail[i + 2], trail[i + 3], stroke);
		}
		CtwTouchKit3.drawHint(canvas, "Trace round the door to cut it out", fill, text);
	}

	@Override
	void onTouch(int action, float x, float y) {
		long t = now();
		switch (action) {
		case TOUCH_DOWN:
			pad.down(x, y, t);
			addTrail(x, y);
			break;
		case TOUCH_MOVE: {
			float[] s = pad.move(x, y, t);
			if (s != null) {
				input.setStick(s[0], s[1]);
				addTrail(x, y);
			}
			break;
		}
		case TOUCH_UP:
			pad.up(t);
			input.setStick(0, 0);
			break;
		default:
			break;
		}
	}

	private void addTrail(float x, float y) {
		if (trailCount + 2 > trail.length) {
			System.arraycopy(trail, 2, trail, 0, trail.length - 2);
			trailCount -= 2;
		}
		trail[trailCount++] = x;
		trail[trailCount++] = y;
	}

	@Override
	void reset() {
		pad.up(now());
		trailCount = 0;
		input.releaseAll();
	}
}
