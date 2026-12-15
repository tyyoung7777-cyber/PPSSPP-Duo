package org.ppsspp.ppsspp.duo.games;

// Input to the PSP game. PSP button masks are DuoNative.CTRL_* (Cross 0x4000, Circle 0x2000,
// Square 0x8000, Triangle 0x1000, L 0x100, R 0x200, Start 0x8, Select 0x1, Up 0x10, Right 0x20,
// Down 0x40, Left 0x80). The game reads them as the DS keys by position: Circle = A, Cross = B,
// Triangle = X, Square = Y. The stick is x right, y up, -1..1; the game removes a 0.25 dead zone
// per axis.
interface CtwInput {
	void setButton(int pspMask, boolean down);

	// Hold for ms milliseconds, then release (games poll once per frame: use 80 ms or more).
	void tap(int pspMask, int ms);

	void setStick(float x, float y);

	void releaseAll();
}
