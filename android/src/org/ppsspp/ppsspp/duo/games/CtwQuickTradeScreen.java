package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;

// Quick trading (quicktradingapp, type 61). DS: drag drug icons between the bag and the
// dealer's briefcase. PSP: a menu; action 0x2B (Cross) confirms (0x08BB2F44), the rest is the
// game's menu navigation. Touch: a d-pad and Cross / Circle / Triangle buttons in DS layout. The
// DS trade backgrounds don't decode with dsbg yet (screen layout differs), so this one is plain.
final class CtwQuickTradeScreen extends CtwBatch3Screen {
	static final int TYPE = 61;
	static final int VTABLE = 0x08BB3DC8;

	private final CtwTouchKit3.Button[] buttons = {
		new CtwTouchKit3.Button(34, 82, 62, 108, CtwTouchKit3.UP, "^"),
		new CtwTouchKit3.Button(34, 138, 62, 164, CtwTouchKit3.DOWN, "v"),
		new CtwTouchKit3.Button(6, 110, 34, 136, CtwTouchKit3.LEFT, "<"),
		new CtwTouchKit3.Button(62, 110, 90, 136, CtwTouchKit3.RIGHT, ">"),
		new CtwTouchKit3.Button(176, 132, 250, 164, CtwTouchKit3.CROSS, "Trade"),
		new CtwTouchKit3.Button(176, 92, 250, 124, CtwTouchKit3.CIRCLE, "Back"),
		new CtwTouchKit3.Button(100, 150, 168, 182, CtwTouchKit3.TRIANGLE, "Options"),
		new CtwTouchKit3.Button(6, 22, 60, 44, CtwTouchKit3.LTRIGGER, "L"),
		new CtwTouchKit3.Button(196, 22, 250, 44, CtwTouchKit3.RTRIGGER, "R"),
	};
	private CtwTouchKit3.Button held;

	@Override int appType() { return TYPE; }
	@Override int vtable() { return VTABLE; }
	@Override int appSize() { return 0x15C; }
	@Override String[] backgrounds() { return new String[0]; }
	@Override String palette() { return "tradebackgroundpalette.pal"; }

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		drawBackgrounds(canvas, bg);
		CtwTouchKit3.drawButtons(canvas, buttons, fill, text);
		CtwTouchKit3.drawHint(canvas, "Quick trade", fill, text);
	}

	@Override
	void onTouch(int action, float x, float y) {
		if (action == TOUCH_DOWN) {
			held = CtwTouchKit3.hit(buttons, x, y);
			if (held != null) {
				held.held = true;
				input.setButton(held.mask, true);
			}
		} else if (action == TOUCH_UP && held != null) {
			held.held = false;
			input.setButton(held.mask, false);
			held = null;
		}
	}

	@Override
	void reset() {
		for (CtwTouchKit3.Button b : buttons) {
			b.held = false;
		}
		held = null;
		input.releaseAll();
	}
}
