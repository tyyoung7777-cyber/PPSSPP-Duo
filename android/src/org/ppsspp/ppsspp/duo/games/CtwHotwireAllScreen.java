package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;

// Hotwiring (app type 56): the easy tier on CtwHotwireEasyScreen, medium and hard on CtwHotwireTiersScreen.
// The tier is P+0x374, so the choice is made per state.
final class CtwHotwireAllScreen extends CtwScreen {
	private final CtwHotwireEasyScreen easy = new CtwHotwireEasyScreen();
	private final CtwHotwireTiersScreen tiers = new CtwHotwireTiersScreen();
	private final Bitmap[] easyBg = new Bitmap[3];
	private CtwScreen active;

	@Override
	int appType() {
		return easy.appType();
	}

	@Override
	int vtable() {
		return easy.vtable();
	}

	@Override
	int appSize() {
		return Math.max(easy.appSize(), tiers.appSize());
	}

	// hw_easy, hw_medium, hw_bluescreen, hw_hard (CtwHotwireTiersScreen's order).
	@Override
	String[] backgrounds() {
		return tiers.backgrounds();
	}

	@Override
	String palette() {
		return easy.palette();
	}

	@Override
	void onState(byte[] app) {
		CtwScreen next = CtwHotwireTiersScreen.handles(app) ? tiers : easy;
		if (next != active) {
			if (active != null) {
				active.reset();
			}
			active = next;
			active.input = input;
			active.reset();
		}
		active.onState(app);
	}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		if (active == tiers) {
			tiers.draw(canvas, bg);
			return;
		}
		// CtwHotwireEasyScreen's own order is hw_easy, hw_medium, hw_hard.
		Bitmap[] b = null;
		if (bg != null && bg.length >= 4) {
			easyBg[0] = bg[0];
			easyBg[1] = bg[1];
			easyBg[2] = bg[3];
			b = easyBg;
		}
		easy.draw(canvas, b);
	}

	@Override
	void onTouch(int action, float x, float y) {
		if (active != null) {
			active.onTouch(action, x, y);
		}
	}

	@Override
	void reset() {
		easy.input = input;
		tiers.input = input;
		easy.reset();
		tiers.reset();
		active = null;
	}
}
