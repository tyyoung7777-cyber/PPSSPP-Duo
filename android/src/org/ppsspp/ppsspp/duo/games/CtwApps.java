package org.ppsspp.ppsspp.duo.games;

// Sub-screen app types of Chinatown Wars PSP (ULUS10490 1.01), from the factory 0x0898ED9C.
// See APP_TYPES.md. vtable 0 = not known (the type check alone is used).
final class CtwApps {
	private CtwApps() {}

	static final int[] TYPES = {
		0, 1, 2, 4, 5, 6, 16, 17, 18, 25, 26, 28, 29, 31, 34, 35, 36, 37, 38, 39, 40, 45, 46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 59, 60, 61, 62, 63, 64, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74, 75, 77, 78, 79, 80, 81, 82, 83,
	};
	static final String[] NAMES = {
		"desktopex", "messengerapp", "friendlistapp", "mpstatsapp", "(unknown)", "internettradingapp_psp", "hudapp", "deatharrestapp", "mapapp", "hostscreenpspapp", "hostselectpspapp", "pausebriefapp", "pausegameapp", "pausestatsapp", "dlcnotifyapp", "tradestatsapp", "contactsapp", "autosavequeryapp", "emailapp", "replaylevelapp", "ammozoneapp", "settingsapp", "controlconfigapp", "radioapp", "vigilanteapp", "laptopapp", "safehouseapp", "safehouseapp", "safehouseapp", "singleplayerraceselectapp", "(main program)", "scratchcardapp", "hotwiringapp", "molotovmakingapp", "bombdisposalapp", "dumpsterweaponstashapp", "quicktradingapp", "searchingbodiesapp", "liftgatesmashapp", "liftgatesmashapp", "dumpsterweaponstashapp", "vancuttingapp", "tattooingapp", "drugvanslashapp", "magneticcraneapp", "explodingpolicevansapp", "smashelectroniclockapp", "winchingapp", "rifleconstructionapp", "safecrackingapp", "bombplantingapp", "restartengineapp", "carbombfittingapp", "bugplantingapp", "sinkingcarapp", "enginesabotage", "deedapp", "dummyapp",
	};
	static final int[] VTABLES = {
		0x08BB4BB0, 0x08BB3AC0, 0x08BB4E78, 0x08BB2AB8, 0, 0x08BB5CA8, 0x08BB7C68, 0x08BB2868, 0x08BBEA20, 0x08BB6FF0, 0x08BB3888, 0x08BB36F0, 0x08BB3110, 0x08BB8D70, 0x08BB27C0, 0x08BB5380, 0x08BB3970, 0x08BB33C8, 0x08BBAA60, 0x08BB7A48, 0x08BBC600, 0x08BB5188, 0x08BB4858, 0x08BB4E20, 0x08BB40D0, 0x08BB4290, 0x08BB57A0, 0x08BC6020, 0x08BB9DD8, 0x08BB3E30, 0x08B85B04, 0x08BB80C8, 0x08BB8BA0, 0x08BB9800, 0x08BB6498, 0x08BB87C0, 0x08BB3DC8, 0x08BB42C8, 0x08BB5948, 0x08BB3468, 0x08BBB480, 0x08BB51F8, 0x08BBA440, 0x08BB4470, 0x08BB4A90, 0x08BB5168, 0x08BB6270, 0x08BB4110, 0x08BB5AF0, 0x08BB5810, 0x08BB4378, 0x08BB42E8, 0x08BB45F8, 0x08BB3E20, 0x08BB8ED8, 0x08BB64B8, 0x08BB3108, 0x08BB3050,
	};
	static final int[] SIZES = {
		0x1F4, 0x1D0, 0x26C, 0x25C, 0x1F4, 0x588, 0x350, 0x104, 0x6E4, 0x3E4, 0x27C, 0x1AC, 0x228, 0x1C0, 0xF8, 0xED8, 0x26C, 0x100, 0x5B8, 0x61C, 0x7F4, 0x2AC, 0x130, 0xF50, 0x274, 0x3CC, 0x1AC, 0xCA0, 0xAD4, 0x12C, 0x164, 0x75C, 0x420, 0x32C, 0x190, 0x284, 0x15C, 0x158, 0x118, 0x130, 0x180, 0x2EC, 0x170, 0x348, 0x164, 0x2F0, 0x348, 0x130, 0x1BC, 0x1A4, 0x1AC, 0x2A0, 0x118, 0x114, 0x148, 0x308, 0x128, 0x128,
	};

	static int index(int type) {
		for (int i = 0; i < TYPES.length; i++) {
			if (TYPES[i] == type) {
				return i;
			}
		}
		return -1;
	}

	static String name(int type) {
		int i = index(type);
		return i >= 0 ? NAMES[i] : "type " + type;
	}

	static int vtable(int type) {
		int i = index(type);
		return i >= 0 ? VTABLES[i] : 0;
	}

	static int size(int type) {
		int i = index(type);
		return i >= 0 ? SIZES[i] : 0x400;
	}
}
