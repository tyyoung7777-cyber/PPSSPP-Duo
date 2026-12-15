package org.ppsspp.ppsspp.duo.games;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import org.ppsspp.ppsspp.duo.DuoNative;

// Fallback bottom screen for an app that has no dedicated screen yet: its DS art, a stick you drag
// anywhere, and DS-style A, B, X and Y buttons (Circle, Cross, Triangle and Square: the game reads
// the PSP buttons as the DS keys by position). Rough, but every mini-game is playable from here.
final class CtwGenericScreen extends CtwScreen {
	// App type, DS background (base name), palette: the background with the most of the screen in
	// the DS module that the app was ported from.
	private static final String[][] ART = {
		{"67", "armbackground", "TattooBottomPaletteBg.pal"},  // tattooingapp
		{"59", "disposal_background", "disposalbackgroundpalette.pal"},  // bombdisposalapp
		{"75", "bomb_background2", "BombPlantingPaletteBg.pal"},  // bombplantingapp
		{"79", "BugPlantingBG", "BugScreenPaletteBg.pal"},  // bugplantingapp
		{"78", "carBombBG", "CarbomBottomScreenPaletteBg.pal"},  // carbombfittingapp
		{"82", "deedbackground", "deedbackgroundpalette.pal"},  // deedapp
		{"68", "van_slash_bg", "DrugVanSlashingPaletteBg.pal"},  // drugvanslashapp
		{"60", "Green_dumpsterbackground", "DumpsterScreenPaletteBg.pal"},  // dumpsterweaponstashapp
		{"65", "Green_dumpsterbackground", "DumpsterScreenPaletteBg.pal"},  // dumpsterweaponstashapp
		{"81", "EngineSabotageBG", "SabotageBackgroundPalette.pal"},  // enginesabotage
		{"70", "Policevan_background", "ExpPolicevanPaletteBg.pal"},  // explodingpolicevansapp
		{"63", "GateSmashBG", "GatesmashcoloursBG.pal"},  // liftgatesmashapp
		{"64", "GateSmashBG", "GatesmashcoloursBG.pal"},  // liftgatesmashapp
		{"69", "cranebackground", "MagneticCranePaletteBg.pal"},  // magneticcraneapp
		{"57", "TopPump01", "mol_BottomScreenPaletteBG.pal"},  // molotovmakingapp
		{"77", "RestartEngineBG1", "RestartBottomScreenPaletteBg.pal"},  // restartengineapp
		{"73", "SniperRifleCase_BG", "SniperScreenPaletteBg.pal"},  // rifleconstructionapp
		{"74", "SafeCrackingBG", "SafeScreenPaletteBg.pal"},  // safecrackingapp
		{"55", "SC_burgershot_bg", "SC_ammunation_BottomScreenPalette.pal"},  // scratchcardapp
		{"62", "deadbodybackground", "BodyScreenPaletteBg.pal"},  // searchingbodiesapp
		{"80", "tank_background", "SinkingCarPaletteBg.pal"},  // sinkingcarapp
		{"71", "SmashingLock", "ElectronicBottomPaletteBg.pal"},  // smashelectroniclockapp
		{"66", "van_cutting_background2", "VanScreenBackgroundPalette.pal"},  // vancuttingapp
		{"72", "winch_background", "BoatWinchScreenPaletteBg.pal"},  // winchingapp
		{"48", "police_top", "Police_TopScreenPaletteBg.pal"},  // vigilanteapp
		{"47", "radio_player_top", "Radio_app_BG_palette.pal"},  // radioapp
		{"39", "mission_replay_BG_Top", "Replay_App_Bottom_Palette_BG.pal"},  // replaylevelapp
		{"49", "laptop", "SafehouseTopPaletteBG.pal"},  // laptopapp
		{"38", "app_bg", "BottomScreenPaletteHelpBg.pal"},  // emailapp
	};

	// Buttons in the DS diamond, bottom-right: X top, Y left, A right, B bottom.
	private static final float PAD_X = 214, PAD_Y = 150, PAD_GAP = 22, BUTTON_R = 12;
	private static final String[] LABELS = {"X", "Y", "A", "B"};
	private static final int[] MASKS = {DuoNative.CTRL_TRIANGLE, DuoNative.CTRL_SQUARE, DuoNative.CTRL_CIRCLE, DuoNative.CTRL_CROSS};
	private static final float[][] OFFSETS = {{0, -1}, {-1, 0}, {1, 0}, {0, 1}};
	// The stick reaches full deflection this far from where the finger came down.
	private static final float STICK_RANGE = 28;

	private final int type;
	private final String name;
	private final String[] bases;
	private final String palette;

	private int held = -1;  // button index held by the finger, or -1
	private boolean sticking;
	private float stickX0, stickY0, stickX, stickY;

	private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
	private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final RectF tmp = new RectF();

	CtwGenericScreen(int type) {
		this.type = type;
		this.name = CtwApps.name(type);
		String[] art = artFor(type);
		bases = art != null ? new String[] {art[1]} : new String[0];
		palette = art != null ? art[2] : "mini_BottomScreenPalette.pal";
		stroke.setStyle(Paint.Style.STROKE);
		text.setColor(Color.WHITE);
		text.setTextAlign(Paint.Align.CENTER);
	}

	static String[] artFor(int type) {
		String t = Integer.toString(type);
		for (String[] row : ART) {
			if (row[0].equals(t)) {
				return row;
			}
		}
		return null;
	}

	@Override
	int appType() {
		return type;
	}

	@Override
	int vtable() {
		return CtwApps.vtable(type);
	}

	@Override
	int appSize() {
		return 4;
	}

	@Override
	String[] backgrounds() {
		return bases;
	}

	@Override
	String palette() {
		return palette;
	}

	@Override
	void onState(byte[] app) {
	}

	@Override
	void reset() {
		held = -1;
		sticking = false;
		if (input != null) {
			input.releaseAll();
		}
	}

	@Override
	void draw(Canvas canvas, Bitmap[] bg) {
		if (bg != null && bg.length > 0 && bg[0] != null) {
			tmp.set(0, 0, 256, 192);
			canvas.drawBitmap(bg[0], null, tmp, bitmapPaint);
		}
		text.setTextSize(7);
		tmp.set(2, 2, 6 + text.measureText(name) + 4, 12);
		fill.setColor(0xA0000000);
		canvas.drawRoundRect(tmp, 2, 2, fill);
		text.setTextAlign(Paint.Align.LEFT);
		canvas.drawText(name, 6, 10, text);
		text.setTextAlign(Paint.Align.CENTER);

		if (sticking) {
			stroke.setStrokeWidth(2);
			stroke.setColor(0xA0FFFFFF);
			canvas.drawCircle(stickX0, stickY0, STICK_RANGE, stroke);
			fill.setColor(0xC0FFFFFF);
			canvas.drawCircle(stickX, stickY, 8, fill);
		}
		text.setTextSize(11);
		for (int i = 0; i < LABELS.length; i++) {
			float cx = PAD_X + OFFSETS[i][0] * PAD_GAP, cy = PAD_Y + OFFSETS[i][1] * PAD_GAP;
			fill.setColor(i == held ? 0xF0E6EDF3 : 0xB0202830);
			canvas.drawCircle(cx, cy, BUTTON_R, fill);
			stroke.setStrokeWidth(1.5f);
			stroke.setColor(0xE0E6EDF3);
			canvas.drawCircle(cx, cy, BUTTON_R, stroke);
			text.setColor(i == held ? 0xFF141A22 : Color.WHITE);
			canvas.drawText(LABELS[i], cx, cy + 4, text);
		}
		text.setColor(Color.WHITE);
	}

	@Override
	void onTouch(int action, float x, float y) {
		switch (action) {
		case TOUCH_DOWN: {
			int b = buttonAt(x, y);
			if (b >= 0) {
				held = b;
				input.setButton(MASKS[b], true);
			} else {
				sticking = true;
				stickX0 = stickX = x;
				stickY0 = stickY = y;
				input.setStick(0, 0);
			}
			break;
		}
		case TOUCH_MOVE:
			if (sticking) {
				float dx = x - stickX0, dy = y - stickY0;
				float d = (float)Math.sqrt(dx * dx + dy * dy);
				if (d > STICK_RANGE) {
					dx *= STICK_RANGE / d;
					dy *= STICK_RANGE / d;
				}
				stickX = stickX0 + dx;
				stickY = stickY0 + dy;
				input.setStick(dx / STICK_RANGE, -dy / STICK_RANGE);
			}
			break;
		default:
			if (held >= 0) {
				input.setButton(MASKS[held], false);
				held = -1;
			}
			if (sticking) {
				sticking = false;
				input.setStick(0, 0);
			}
			break;
		}
	}

	private static int buttonAt(float x, float y) {
		for (int i = 0; i < LABELS.length; i++) {
			float cx = PAD_X + OFFSETS[i][0] * PAD_GAP, cy = PAD_Y + OFFSETS[i][1] * PAD_GAP;
			float dx = x - cx, dy = y - cy;
			if (dx * dx + dy * dy <= (BUTTON_R + 3) * (BUTTON_R + 3)) {
				return i;
			}
		}
		return -1;
	}
}
