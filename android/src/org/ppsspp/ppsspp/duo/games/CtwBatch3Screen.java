package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

// Common drawing and timing for the batch 3 screens.
abstract class CtwBatch3Screen extends CtwScreen {
	protected final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
	protected final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
	protected final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
	protected final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Rect src = new Rect(0, 0, 256, 192);
	private final RectF dst = new RectF();

	// The app object as last seen.
	protected byte[] app;

	// Clock, replaceable by tests.
	static java.util.function.LongSupplier clock = System::currentTimeMillis;

	long now() {
		return clock.getAsLong();
	}

	CtwBatch3Screen() {
		stroke.setStyle(Paint.Style.STROKE);
		text.setColor(Color.WHITE);
		text.setTextAlign(Paint.Align.CENTER);
		dst.set(0, 0, 256, 192);
	}

	@Override
	void onState(byte[] app) {
		this.app = app;
		idle();
	}

	// Called every poll after the state is stored.
	void idle() {}

	protected void drawBackgrounds(Canvas canvas, Bitmap[] bg) {
		fill.setColor(0xFF1E242C);
		canvas.drawRect(dst, fill);
		if (bg == null) {
			return;
		}
		for (Bitmap b : bg) {
			if (b != null) {
				canvas.drawBitmap(b, src, dst, bmpPaint);
			}
		}
	}
}
