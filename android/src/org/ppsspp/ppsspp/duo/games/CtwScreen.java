package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;

// One DS-style bottom screen for one sub-screen "app" of Chinatown Wars PSP (ULUS10490 1.01).
//
// The framework (CtwDuoMod) finds the running app through the app manager at 0x08C11258
// (+0 = app object P, +0xB14 = app type), checks P+0xA0 against vtable(), watches appSize() bytes
// of P and hands them to onState() every poll. Drawing and touch are in DS bottom-screen pixels
// (256x192): the canvas is already scaled and translated.
abstract class CtwScreen {
	static final int TOUCH_DOWN = 0;
	static final int TOUCH_MOVE = 1;
	static final int TOUCH_UP = 2;

	// Set by the framework before the first onState().
	CtwInput input;

	// PSP app type (manager +0xB14) this screen handles.
	abstract int appType();

	// The app object's vtable pointer (P+0xA0) while the app is alive.
	abstract int vtable();

	// How many bytes of the app object to watch, from P.
	int appSize() {
		return 0x420;
	}

	// DS background layers, bottom first: base names, e.g. "hw_easy" for hw_easy_screen.bin and
	// hw_easy_tiles.bin in ROM.WAD. May be empty.
	abstract String[] backgrounds();

	// Palette for the backgrounds, e.g. "mini_BottomScreenPalette.pal".
	abstract String palette();

	// A fresh copy of the app object (UI thread).
	abstract void onState(byte[] app);

	// Draw in DS pixels. bg[i] is backgrounds()[i] decoded (256x192), or null while loading or
	// if it isn't on the disc.
	abstract void draw(Canvas canvas, Bitmap[] bg);

	// Touch in DS pixels.
	abstract void onTouch(int action, float x, float y);

	// The app started or ended: release whatever is held, forget the gesture.
	abstract void reset();

	static int u32(byte[] b, int off) {
		return (b[off] & 0xFF) | (b[off + 1] & 0xFF) << 8 | (b[off + 2] & 0xFF) << 16 | (b[off + 3] & 0xFF) << 24;
	}

	static int u16(byte[] b, int off) {
		return (b[off] & 0xFF) | (b[off + 1] & 0xFF) << 8;
	}

	static float f32(byte[] b, int off) {
		return Float.intBitsToFloat(u32(b, off));
	}
}
