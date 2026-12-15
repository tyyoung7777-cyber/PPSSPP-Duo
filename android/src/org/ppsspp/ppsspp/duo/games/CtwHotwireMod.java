package org.ppsspp.ppsspp.duo.games;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;

import org.ppsspp.ppsspp.R;
import org.ppsspp.ppsspp.duo.DuoMod;
import org.ppsspp.ppsspp.duo.DuoModContext;
import org.ppsspp.ppsspp.duo.DuoNative;
import org.ppsspp.ppsspp.duo.DuoStatus;

import java.util.HashMap;
import java.util.Map;
import java.util.zip.CRC32;

// Grand Theft Auto: Chinatown Wars (PSP, ULUS10490 1.01): brings back the DS version's touch
// hotwiring on the second screen.
//
// The PSP version plays it with Cross (put the screwdriver in the lock) and the analog stick
// (turn it). Its DS touch handlers are still in the class but empty, so touches are turned into
// those inputs and the game's own logic decides the outcome. The bottom screen follows the DS
// layout (ov148) and draws on the DS art, which the PSP disc still has in ROM.WAD.
//
// Memory (from the PSP code):
//   0x08C11258        sub-screen app manager: +0 the current app object (P), +0xB14 the app type
//                     (56 = hotwiring)
//   P+0xA0            vtable, 0x08BB8BA0 while the hotwiring app is alive
//   P+0xF8            stage: 0 put in the screwdriver, 1 insert animation, 2+ turning
//   P+0x374           tier: 1 easy, 2 medium, 3 hard
//   P+0x3A0           direction to turn: 1 clockwise, 2 counter-clockwise (as seen on screen)
//   P+0x3E0 (float)   progress of the current turn, 0..1
// The detector counts a frame when the stick turned the right way and x*x + y*y > 0.8 after a
// 0.25 dead zone per axis, so the stick is pushed to the square's edge, not the circle's.
public final class CtwHotwireMod extends DuoMod {
	public static final String ID = "ctw_hotwire";
	private static final String TAG = "PPSSPPDuo";

	private static final String[] GAME_IDS = {"ULUS10490"};

	private static final int MANAGER = 0x08C11258;
	private static final int MANAGER_SIZE = 0xB18;
	private static final int APP_TYPE_OFFSET = 0xB14;
	private static final int APP_TYPE_HOTWIRING = 56;
	private static final int HOTWIRING_VTABLE = 0x08BB8BA0;
	private static final int APP_SIZE = 0x420;
	// Code of the loaded app overlay, only to name the app in the status line.
	private static final int APP_SLOT = 0x08BB2490;
	private static final int APP_SIG_SIZE = 256;

	private static final int W_MANAGER = 0;
	private static final int W_SLOT = 1;
	private static final int W_APP = 2;

	// DS bottom screen, the space the art and the touch geometry are in.
	static final int DS_W = 256;
	static final int DS_H = 192;

	private DuoModContext host;
	private HotwireView view;
	private CtwHotwireArt art;
	private boolean artRequested;

	private int watchedApp;
	private int slotCrc;

	private static final Map<Integer, String> APPS = new HashMap<>();

	static {
		APPS.put(0xCBC82D05, "ammozoneapp");
		APPS.put(0x0A9CB531, "autosavequeryapp");
		APPS.put(0x3EC87B86, "bombdisposalapp");
		APPS.put(0x6688F36D, "bombplantingapp");
		APPS.put(0x43B67050, "bugplantingapp");
		APPS.put(0x5655C026, "carbombfittingapp");
		APPS.put(0xF8A5186D, "contactsapp");
		APPS.put(0x5E325239, "controlconfigapp");
		APPS.put(0x210E9EFC, "deatharrestapp");
		APPS.put(0x6F69438A, "deedapp");
		APPS.put(0x3813D6EE, "desktopex");
		APPS.put(0x6959A258, "dlcnotifyapp");
		APPS.put(0x88A9852D, "drugvanslashapp");
		APPS.put(0x43D93B69, "dummyapp");
		APPS.put(0xAFE8419B, "dumpsterweaponstashapp");
		APPS.put(0x21B5EDBB, "emailapp");
		APPS.put(0xB1B7FBDF, "enginesabotage");
		APPS.put(0x62C0AED6, "explodingpolicevansapp");
		APPS.put(0x90832AD8, "friendlistapp");
		APPS.put(0xA2A955CB, "hostscreenpspapp");
		APPS.put(0xE6CAED99, "hostselectpspapp");
		APPS.put(0xD88DDD85, "hotwiringapp");
		APPS.put(0x704AEEC1, "hudapp");
		APPS.put(0xE1A6D40E, "internettradingapp_psp");
		APPS.put(0x91D5D328, "laptopapp");
		APPS.put(0x3FC32D01, "liftgatesmashapp");
		APPS.put(0x1722C87D, "magneticcraneapp");
		APPS.put(0x057C6093, "mapapp");
		APPS.put(0x141FF1FD, "messengerapp");
		APPS.put(0x218C61E1, "molotovmakingapp");
		APPS.put(0xD6127CA6, "mpstatsapp");
		APPS.put(0x12C0B4E9, "pausebriefapp");
		APPS.put(0xC6CBA1E7, "pausegameapp");
		APPS.put(0xCF679F4E, "pausestatsapp");
		APPS.put(0x23DFD634, "quicktradingapp");
		APPS.put(0x24797A3D, "radioapp");
		APPS.put(0x59973BC9, "replaylevelapp");
		APPS.put(0xAA50935D, "restartengineapp");
		APPS.put(0xCE10C240, "rifleconstructionapp");
		APPS.put(0x2F51B5C7, "safecrackingapp");
		APPS.put(0xF12A10EF, "safehouseapp");
		APPS.put(0x436673DF, "scratchcardapp");
		APPS.put(0x0E4D6C74, "searchingbodiesapp");
		APPS.put(0x04EFB14C, "settingsapp");
		APPS.put(0x5F48F84B, "singleplayerraceselectapp");
		APPS.put(0xA67FDDA2, "sinkingcarapp");
		APPS.put(0xC0938A07, "smashelectroniclockapp");
		APPS.put(0x9985CA65, "tattooingapp");
		APPS.put(0x14B4F1C4, "tradestatsapp");
		APPS.put(0x15C12DF2, "vancuttingapp");
		APPS.put(0x0B45B46D, "vigilanteapp");
		APPS.put(0xFFAB2F92, "winchingapp");
	}

	static boolean isCtw(DuoStatus s) {
		for (String id : GAME_IDS) {
			if (id.equals(s.gameId)) {
				return true;
			}
		}
		return false;
	}

	@Override
	public String getId() {
		return ID;
	}

	@Override
	public String getTitle(Context context) {
		return context.getString(R.string.duo_mod_ctw_hotwire);
	}

	@Override
	public String getDescription(Context context) {
		return context.getString(R.string.duo_mod_ctw_hotwire_desc);
	}

	@Override
	public int getPriority(DuoStatus status) {
		return isCtw(status) ? 100 : -1;
	}

	@Override
	public long getStatusIntervalMs() {
		return 50;
	}

	@Override
	public View onCreateView(DuoModContext host) {
		this.host = host;
		artRequested = false;
		slotCrc = 0;
		view = new HotwireView(host.getContext(), new GameInput(host));
		view.setArt(art);
		watchApp(0);
		return view;
	}

	@Override
	public void onDestroyView() {
		if (view != null) {
			view.input.releaseAll();
		}
		view = null;
		host = null;
	}

	@Override
	public void onHostPause() {
		if (view != null) {
			view.input.releaseAll();
		}
	}

	private void watchApp(int app) {
		watchedApp = app;
		if (app != 0) {
			host.setMemoryWatches(new int[] {MANAGER, APP_SLOT, app}, new int[] {MANAGER_SIZE, APP_SIG_SIZE, APP_SIZE});
		} else {
			host.setMemoryWatches(new int[] {MANAGER, APP_SLOT}, new int[] {MANAGER_SIZE, APP_SIG_SIZE});
		}
	}

	@Override
	public void onStatus(DuoStatus s) {
		if (view == null) {
			return;
		}
		if (!s.hasGame() || !isCtw(s)) {
			view.setState(null);
			return;
		}
		if (!artRequested) {
			artRequested = true;
			CtwHotwireArt.load(host, loaded -> {
				art = loaded;
				if (view != null) {
					view.setArt(loaded);
				}
				Log.i(TAG, "CTW hotwire: art " + (loaded != null ? "loaded" : "not readable"));
			});
		}

		byte[] slot = host.readMemoryWatch(W_SLOT);
		if (slot != null) {
			CRC32 crc = new CRC32();
			crc.update(slot, 0, slot.length);
			int c = (int)crc.getValue();
			if (c != slotCrc) {
				slotCrc = c;
				String name = APPS.get(c);
				Log.i(TAG, "CTW hotwire: app overlay " + (name != null ? name : String.format("unknown %08x", c)));
			}
			String name = APPS.get(slotCrc);
			view.setAppName(name != null ? name : "");
		}

		byte[] mgr = host.readMemoryWatch(W_MANAGER);
		if (mgr == null) {
			// Watches read null until the next frame after they're set: wait.
			return;
		}
		int app = u32(mgr, 0);
		int type = u32(mgr, APP_TYPE_OFFSET);
		if (type != APP_TYPE_HOTWIRING || !inRam(app)) {
			if (watchedApp != 0) {
				watchApp(0);
			}
			view.setState(null);
			return;
		}
		if (app != watchedApp) {
			watchApp(app);
			return;
		}
		byte[] p = host.readMemoryWatch(W_APP);
		if (p == null) {
			return;
		}
		if (u32(p, 0xA0) != HOTWIRING_VTABLE) {
			view.setState(null);
			return;
		}
		HotwireState st = new HotwireState();
		st.app = app;
		st.stage = u32(p, 0xF8);
		st.tier = u32(p, 0x374);
		st.direction = u32(p, 0x3A0);
		st.progress = Float.intBitsToFloat(u32(p, 0x3E0));
		view.setState(st);
	}

	private static boolean inRam(int addr) {
		return addr >= 0x08800000 && addr < 0x0A000000;
	}

	private static int u32(byte[] b, int off) {
		return (b[off] & 0xFF) | (b[off + 1] & 0xFF) << 8 | (b[off + 2] & 0xFF) << 16 | (b[off + 3] & 0xFF) << 24;
	}

	static final class HotwireState {
		int app;
		int stage;
		int tier;
		int direction;
		float progress;

		boolean sameSession(HotwireState o) {
			return o != null && o.app == app;
		}
	}

	// Turns the touch gestures into PSP input. Kept apart from the view so it can be swapped for
	// direct writes to the app's state later.
	static final class GameInput {
		private final DuoModContext host;
		private boolean crossDown;
		private boolean stickMoved;
		private final Handler handler = new Handler(Looper.getMainLooper());
		private final Runnable releaseCross = () -> setCross(false);

		GameInput(DuoModContext host) {
			this.host = host;
		}

		void setCross(boolean down) {
			if (down != crossDown) {
				crossDown = down;
				host.pressButton(DuoNative.CTRL_CROSS, down);
			}
		}

		// A few frames of Cross: the game reads it once per frame.
		void tapCross() {
			handler.removeCallbacks(releaseCross);
			setCross(true);
			handler.postDelayed(releaseCross, 100);
		}

		// x right and y up, -1..1.
		void setStick(float x, float y) {
			host.setAnalog(DuoNative.STICK_LEFT, x, y);
			stickMoved = x != 0 || y != 0;
		}

		void releaseAll() {
			handler.removeCallbacks(releaseCross);
			setCross(false);
			if (stickMoved) {
				setStick(0, 0);
			}
		}
	}

	// The DS-style bottom screen. Geometry is in DS pixels (256x192), taken from the DS version's
	// hotwiring code, and scaled to the view.
	static final class HotwireView extends View {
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

		final GameInput input;
		private CtwHotwireArt art;
		private HotwireState state;
		private String appName = "";

		private boolean dragging;
		private boolean inserted;  // we pressed Cross and wait for the game to start the animation
		private long insertedAt;
		private float driverX = DRIVER_REST_X, driverY = DRIVER_REST_Y;
		private float grabX, grabY, downX, downY;
		private boolean turning;
		private float keyAngle;  // what the finger turned so far, for the picture (radians, ccw +)
		private float lastFingerAngle;
		private float arrowSpin;
		private int pointerId = -1;

		private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
		private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final Rect src = new Rect(0, 0, DS_W, DS_H);
		private final RectF dst = new RectF();
		private final RectF tmp = new RectF();
		private float scale = 1, offX, offY;

		HotwireView(Context context, GameInput input) {
			super(context);
			this.input = input;
			stroke.setStyle(Paint.Style.STROKE);
			text.setColor(Color.WHITE);
			text.setTextAlign(Paint.Align.CENTER);
		}

		void setArt(CtwHotwireArt art) {
			this.art = art;
			invalidate();
		}

		void setAppName(String name) {
			if (!name.equals(appName)) {
				appName = name;
				invalidate();
			}
		}

		void setState(HotwireState st) {
			boolean newSession = st != null && !st.sameSession(state);
			boolean ended = st == null && state != null;
			if (newSession || ended) {
				resetTouch();
			}
			if (st != null && st.stage == 0 && inserted && System.nanoTime() - insertedAt > 1_000_000_000L) {
				// The game didn't take the press: give the screwdriver back.
				inserted = false;
				driverX = DRIVER_REST_X;
				driverY = DRIVER_REST_Y;
			}
			if (st != null && state != null && st.stage != state.stage) {
				// The game moved on: the insert went through, or a turn finished.
				inserted = false;
				turning = false;
				input.setStick(0, 0);
			}
			state = st;
			invalidate();
		}

		private void resetTouch() {
			dragging = false;
			inserted = false;
			turning = false;
			driverX = DRIVER_REST_X;
			driverY = DRIVER_REST_Y;
			keyAngle = 0;
			pointerId = -1;
			input.releaseAll();
		}

		private boolean isEasy() {
			return state != null && state.tier <= 1;
		}

		@Override
		protected void onSizeChanged(int w, int h, int oldw, int oldh) {
			super.onSizeChanged(w, h, oldw, oldh);
			scale = Math.min(w / (float)DS_W, h / (float)DS_H);
			offX = (w - DS_W * scale) / 2;
			offY = (h - DS_H * scale) / 2;
			dst.set(offX, offY, offX + DS_W * scale, offY + DS_H * scale);
		}

		private float toDsX(float x) {
			return (x - offX) / scale;
		}

		private float toDsY(float y) {
			return (y - offY) / scale;
		}

		@Override
		protected void onDraw(Canvas canvas) {
			canvas.drawColor(Color.BLACK);
			int tier = state == null ? CtwHotwireArt.EASY : state.tier >= 3 ? CtwHotwireArt.HARD : state.tier == 2 ? CtwHotwireArt.MEDIUM : CtwHotwireArt.EASY;
			Bitmap bg = art != null ? art.background(tier) : null;
			fill.setColor(0xFF1E242C);
			canvas.drawRect(dst, fill);
			if (bg != null) {
				canvas.drawBitmap(bg, src, dst, bitmapPaint);
			}
			if (state == null) {
				fill.setColor(0xB0000000);
				canvas.drawRect(dst, fill);
				text.setTextSize(9 * scale);
				canvas.drawText(getContext().getString(R.string.duo_ctw_hotwire_waiting), offX + DS_W * scale / 2, offY + DS_H * scale / 2, text);
				drawStatusLine(canvas);
				return;
			}
			if (!isEasy()) {
				text.setTextSize(8 * scale);
				drawLabel(canvas, getContext().getString(R.string.duo_ctw_hotwire_buttons_only), offX + DS_W * scale / 2, offY + DS_H * scale / 2);
				drawStatusLine(canvas);
				return;
			}

			canvas.save();
			canvas.translate(offX, offY);
			canvas.scale(scale, scale);
			boolean turnStage = state.stage >= 2;
			if (state.stage == 0 && !inserted) {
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
			canvas.restore();

			text.setTextSize(8 * scale);
			String hint;
			if (!turnStage) {
				hint = getContext().getString(R.string.duo_ctw_hotwire_hint_insert);
			} else if (state.direction == 1) {
				hint = getContext().getString(R.string.duo_ctw_hotwire_hint_cw);
			} else {
				hint = getContext().getString(R.string.duo_ctw_hotwire_hint_ccw);
			}
			drawLabel(canvas, hint, offX + DS_W * scale / 2, offY + 14 * scale);
			drawStatusLine(canvas);
			if (turnStage && !turning) {
				// Keep the hint arrow spinning.
				postInvalidateOnAnimation();
			}
		}

		private void drawStatusLine(Canvas canvas) {
			if (appName.isEmpty() || offY < 12) {
				return;
			}
			text.setTextSize(Math.min(offY * 0.4f, 28));
			text.setColor(0xFF8B98A5);
			canvas.drawText(appName, getWidth() / 2f, getHeight() - offY / 2, text);
			text.setColor(Color.WHITE);
		}

		private void drawLabel(Canvas canvas, String s, float cx, float baseline) {
			float w = text.measureText(s);
			float h = text.getTextSize();
			tmp.set(cx - w / 2 - h * 0.4f, baseline - h, cx + w / 2 + h * 0.4f, baseline + h * 0.35f);
			fill.setColor(0xC0000000);
			canvas.drawRoundRect(tmp, h * 0.3f, h * 0.3f, fill);
			canvas.drawText(s, cx, baseline, text);
		}

		// Placeholder screwdriver at sprite position (x, y): handle in the grab box, shaft down-left
		// to the tip.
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
			tmp.set(TURN_X - r, TURN_Y - r, TURN_X + r, TURN_Y + r);
			stroke.setStrokeWidth(4);
			stroke.setColor(0x60FFFFFF);
			canvas.drawCircle(TURN_X, TURN_Y, r, stroke);
			float p = Math.max(0, Math.min(1, state.progress));
			if (p > 0) {
				stroke.setColor(0xFF4CC38A);
				boolean ccw = state.direction != 1;
				canvas.drawArc(tmp, -90, (ccw ? -360 : 360) * p, false, stroke);
			}
			if (!turning) {
				boolean ccw = state.direction != 1;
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
		public boolean onTouchEvent(MotionEvent ev) {
			if (state == null || !isEasy()) {
				return true;
			}
			int action = ev.getActionMasked();
			int index = ev.getActionIndex();
			switch (action) {
			case MotionEvent.ACTION_DOWN:
			case MotionEvent.ACTION_POINTER_DOWN:
				if (pointerId == -1) {
					pointerId = ev.getPointerId(index);
					touchDown(toDsX(ev.getX(index)), toDsY(ev.getY(index)));
				}
				break;
			case MotionEvent.ACTION_MOVE: {
				int i = ev.findPointerIndex(pointerId);
				if (i >= 0) {
					touchMove(toDsX(ev.getX(i)), toDsY(ev.getY(i)));
				}
				break;
			}
			case MotionEvent.ACTION_UP:
			case MotionEvent.ACTION_POINTER_UP:
				if (ev.getPointerId(index) == pointerId) {
					touchUp();
					pointerId = -1;
				}
				break;
			case MotionEvent.ACTION_CANCEL:
				touchUp();
				pointerId = -1;
				break;
			default:
				break;
			}
			return true;
		}

		private void touchDown(float x, float y) {
			if (state == null || !isEasy()) {
				return;
			}
			if (state.stage == 0 && !inserted) {
				if (x > driverX + GRAB_X0 && x < driverX + GRAB_X1 && y > driverY + GRAB_Y0 && y < driverY + GRAB_Y1) {
					dragging = true;
					grabX = driverX;
					grabY = driverY;
					downX = x;
					downY = y;
					invalidate();
				}
			} else if (state.stage >= 2) {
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
					input.tapCross();
				}
				invalidate();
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
				invalidate();
			}
			if (turning) {
				turning = false;
				input.setStick(0, 0);
				invalidate();
			}
		}

		// The stick points the way the finger is from the turning point, pushed out to the square's
		// edge, so drawing circles turns the stick in circles the way the PSP version is played.
		private void steer(float x, float y) {
			float dx = x - TURN_X, dy = y - TURN_Y;
			float m = Math.max(Math.abs(dx), Math.abs(dy));
			if (m < 0.001f) {
				input.setStick(0, 0);
				return;
			}
			input.setStick(dx / m, -dy / m);
			invalidate();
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
}
