package org.ppsspp.ppsspp.duo.games;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Grand Theft Auto: Chinatown Wars (PSP, ULUS10490 1.01) with the DS version's touch screens on the
// second screen.
//
// The PSP game still runs the DS version's sub-screen "apps" (mini-games, PDA, HUD), drawn on its
// one screen. The app manager at 0x08C11258 holds the live app object (P) at +0 and the app type at
// +0xB14; the app's class vtable is at P+0xA0 (see CtwApps). For the running app this mod picks a
// CtwScreen: a dedicated one when there is one, otherwise CtwGenericScreen (the app's DS art and touch
// buttons), and hands it a copy of P every poll.
public final class CtwDuoMod extends DuoMod {
	public static final String ID = "ctw";
	private static final String TAG = "PPSSPPDuo";

	private static final String[] GAME_IDS = {"ULUS10490"};

	private static final int MANAGER = 0x08C11258;
	private static final int MANAGER_SIZE = 0xB18;
	private static final int APP_TYPE_OFFSET = 0xB14;
	private static final int VTABLE_OFFSET = 0xA0;

	private static final int W_MANAGER = 0;
	private static final int W_APP = 1;

	static final int DS_W = 256;
	static final int DS_H = 192;

	// Dedicated screens. Add one line per new CtwScreen class.
	static List<CtwScreen> createScreens() {
		List<CtwScreen> screens = new ArrayList<>();
		screens.add(new CtwHotwireAllScreen());
		screens.add(new CtwHudScreen());
		screens.add(new CtwBombDisposalScreen());
		screens.add(new CtwSafeCrackingScreen());
		screens.add(new CtwSmashLockScreen());
		screens.add(new CtwTattooScreen());
		screens.add(new CtwMolotovScreen());
		screens.add(new CtwScratchCardScreen());
		screens.add(new CtwRifleScreen());
		screens.add(new CtwDumpsterScreen());
		screens.add(new CtwVanSlashScreen());
		screens.add(new CtwVanCuttingScreen());
		screens.add(new CtwPoliceVanScreen());
		screens.add(new CtwSearchBodyScreen());
		screens.add(new CtwDeedScreen());
		screens.add(new CtwQuickTradeScreen());
		for (CtwScreen s : CtwBatch4Screens.all()) {
			screens.add(s);
		}
		return screens;
	}

	private DuoModContext host;
	private ScreenView view;
	private Input input;
	private final Map<Integer, CtwScreen> screens = new HashMap<>();

	private int watchedApp;
	private int watchedSize;
	private CtwScreen watchedScreen;
	// Screens whose extra files were requested (once per view).
	private final java.util.Set<CtwScreen> filesRequested = new java.util.HashSet<>();
	private int appType = -1;
	private CtwScreen current;
	private boolean currentAlive;
	private int currentApp;
	private int artRequest;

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
		input = new Input(host);
		screens.clear();
		for (CtwScreen s : createScreens()) {
			s.input = input;
			screens.put(s.appType(), s);
		}
		current = null;
		currentAlive = false;
		appType = -1;
		filesRequested.clear();
		view = new ScreenView(host.getContext());
		watch(0, 0, null);
		return view;
	}

	@Override
	public void onDestroyView() {
		if (current != null) {
			current.reset();
		}
		if (input != null) {
			input.releaseAll();
		}
		current = null;
		view = null;
		host = null;
	}

	@Override
	public void onHostPause() {
		if (input != null) {
			input.releaseAll();
		}
	}

	private void watch(int app, int size, CtwScreen screen) {
		watchedApp = app;
		watchedSize = size;
		watchedScreen = screen;
		if (app == 0) {
			host.setMemoryWatches(new int[] {MANAGER}, new int[] {MANAGER_SIZE});
			return;
		}
		int[] extraAddr = new int[0];
		int[] extraSize = new int[0];
		if (screen instanceof CtwScreenExtras.Watches) {
			CtwScreenExtras.Watches w = (CtwScreenExtras.Watches)screen;
			extraAddr = w.extraAddresses();
			extraSize = w.extraSizes();
		}
		int n = Math.min(extraAddr.length, 14);
		int[] addresses = new int[2 + n];
		int[] sizes = new int[2 + n];
		addresses[0] = MANAGER;
		sizes[0] = MANAGER_SIZE;
		addresses[1] = app;
		sizes[1] = size;
		for (int i = 0; i < n; i++) {
			addresses[2 + i] = extraAddr[i];
			sizes[2 + i] = extraSize[i];
		}
		host.setMemoryWatches(addresses, sizes);
	}

	private CtwScreen screenFor(int type) {
		CtwScreen s = screens.get(type);
		if (s == null && CtwApps.index(type) >= 0) {
			s = new CtwGenericScreen(type);
			s.input = input;
			screens.put(type, s);
		}
		return s;
	}

	@Override
	public void onStatus(DuoStatus st) {
		if (view == null) {
			return;
		}
		if (!st.hasGame() || !isCtw(st)) {
			switchTo(null, -1, 0);
			return;
		}
		byte[] mgr = host.readMemoryWatch(W_MANAGER);
		if (mgr == null) {
			// Watches read null until the next frame after they're set: wait.
			return;
		}
		int app = CtwScreen.u32(mgr, 0);
		int type = CtwScreen.u32(mgr, APP_TYPE_OFFSET);
		CtwScreen screen = inRam(app) ? screenFor(type) : null;
		if (screen == null) {
			if (watchedApp != 0) {
				watch(0, 0, null);
			}
			switchTo(null, type, 0);
			return;
		}
		int size = Math.max(screen.appSize(), VTABLE_OFFSET + 4);
		if (app != watchedApp || size != watchedSize || screen != watchedScreen) {
			watch(app, size, screen);
			return;
		}
		byte[] p = host.readMemoryWatch(W_APP);
		if (p == null || p.length < size) {
			return;
		}
		int vt = screen.vtable();
		if (vt != 0 && CtwScreen.u32(p, VTABLE_OFFSET) != vt) {
			// The object is gone (or not built yet).
			switchTo(null, type, 0);
			return;
		}
		switchTo(screen, type, app);
		if (screen instanceof CtwScreenExtras.Watches) {
			CtwScreenExtras.Watches w = (CtwScreenExtras.Watches)screen;
			int n = Math.min(w.extraAddresses().length, 14);
			for (int i = 0; i < n; i++) {
				w.onExtra(i, host.readMemoryWatch(W_APP + 1 + i));
			}
		}
		screen.onState(p);
		view.invalidate();
	}

	// A new app object, even of the same type, is a new session.
	private void switchTo(CtwScreen screen, int type, int app) {
		boolean alive = screen != null;
		if (screen == current && alive == currentAlive && app == currentApp) {
			appType = type;
			return;
		}
		if (current != null) {
			current.reset();
		}
		input.releaseAll();
		current = screen;
		currentAlive = alive;
		currentApp = app;
		appType = type;
		view.bg = null;
		if (screen != null) {
			screen.reset();
			Log.i(TAG, "CTW: app " + CtwApps.name(type) + (screens.get(type) instanceof CtwGenericScreen ? " (generic screen)" : ""));
			if (screen instanceof CtwScreenExtras.Files && filesRequested.add(screen)) {
				CtwScreenExtras.Files f = (CtwScreenExtras.Files)screen;
				for (String name : f.extraFiles()) {
					CtwArt.readFile(host, name, data -> f.onFile(name, data));
				}
			}
			int request = ++artRequest;
			String[] bases = screen.backgrounds();
			if (bases.length > 0) {
				CtwArt.loadBackgrounds(host, bases, screen.palette(), bg -> {
					if (view != null && request == artRequest) {
						view.bg = bg;
						view.invalidate();
					}
				});
			}
		}
		view.invalidate();
	}

	private static boolean inRam(int addr) {
		return addr >= 0x08800000 && addr < 0x0A000000;
	}

	// PSP input from the second screen. Remembers what it holds, so everything can be let go.
	static final class Input implements CtwInput {
		private final DuoModContext host;
		private final Handler handler = new Handler(Looper.getMainLooper());
		private int held;
		private boolean stickMoved;

		Input(DuoModContext host) {
			this.host = host;
		}

		@Override
		public void setButton(int pspMask, boolean down) {
			boolean isDown = (held & pspMask) == pspMask;
			if (down == isDown) {
				return;
			}
			held = down ? held | pspMask : held & ~pspMask;
			host.pressButton(pspMask, down);
		}

		@Override
		public void tap(int pspMask, int ms) {
			setButton(pspMask, true);
			handler.postDelayed(() -> setButton(pspMask, false), ms);
		}

		@Override
		public void setStick(float x, float y) {
			host.setAnalog(DuoNative.STICK_LEFT, x, y);
			stickMoved = x != 0 || y != 0;
		}

		@Override
		public void releaseAll() {
			handler.removeCallbacksAndMessages(null);
			if (held != 0) {
				host.pressButton(held, false);
				held = 0;
			}
			if (stickMoved) {
				setStick(0, 0);
			}
		}
	}

	// Letterboxed DS bottom screen (256x192) scaled to the display.
	final class ScreenView extends View {
		Bitmap[] bg;
		private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final RectF dst = new RectF();
		private float scale = 1, offX, offY;
		private int pointerId = -1;

		ScreenView(Context context) {
			super(context);
			text.setColor(Color.WHITE);
			text.setTextAlign(Paint.Align.CENTER);
		}

		@Override
		protected void onSizeChanged(int w, int h, int oldw, int oldh) {
			super.onSizeChanged(w, h, oldw, oldh);
			scale = Math.min(w / (float)DS_W, h / (float)DS_H);
			offX = (w - DS_W * scale) / 2;
			offY = (h - DS_H * scale) / 2;
			dst.set(offX, offY, offX + DS_W * scale, offY + DS_H * scale);
		}

		@Override
		protected void onDraw(Canvas canvas) {
			canvas.drawColor(Color.BLACK);
			fill.setColor(0xFF1E242C);
			canvas.drawRect(dst, fill);
			if (current == null || !currentAlive) {
				text.setTextSize(9 * scale);
				canvas.drawText("Chinatown Wars: DS touch screens appear here", offX + DS_W * scale / 2, offY + DS_H * scale / 2, text);
			} else {
				canvas.save();
				canvas.translate(offX, offY);
				canvas.scale(scale, scale);
				current.draw(canvas, bg);
				canvas.restore();
			}
			if (appType >= 0 && offY >= 12) {
				text.setTextSize(Math.min(offY * 0.4f, 28));
				text.setColor(0xFF8B98A5);
				canvas.drawText(CtwApps.name(appType), getWidth() / 2f, getHeight() - offY / 2, text);
				text.setColor(Color.WHITE);
			}
		}

		@Override
		public boolean onTouchEvent(MotionEvent ev) {
			if (current == null || !currentAlive) {
				return true;
			}
			int action = ev.getActionMasked();
			int index = ev.getActionIndex();
			switch (action) {
			case MotionEvent.ACTION_DOWN:
			case MotionEvent.ACTION_POINTER_DOWN:
				if (pointerId == -1) {
					pointerId = ev.getPointerId(index);
					current.onTouch(CtwScreen.TOUCH_DOWN, toDsX(ev.getX(index)), toDsY(ev.getY(index)));
				}
				break;
			case MotionEvent.ACTION_MOVE: {
				int i = ev.findPointerIndex(pointerId);
				if (i >= 0) {
					current.onTouch(CtwScreen.TOUCH_MOVE, toDsX(ev.getX(i)), toDsY(ev.getY(i)));
				}
				break;
			}
			case MotionEvent.ACTION_UP:
			case MotionEvent.ACTION_POINTER_UP:
				if (ev.getPointerId(index) == pointerId) {
					current.onTouch(CtwScreen.TOUCH_UP, toDsX(ev.getX(index)), toDsY(ev.getY(index)));
					pointerId = -1;
				}
				break;
			case MotionEvent.ACTION_CANCEL:
				current.onTouch(CtwScreen.TOUCH_UP, -1000, -1000);
				pointerId = -1;
				break;
			default:
				break;
			}
			invalidate();
			return true;
		}

		private float toDsX(float x) {
			return (x - offX) / scale;
		}

		private float toDsY(float y) {
			return (y - offY) / scale;
		}
	}
}
