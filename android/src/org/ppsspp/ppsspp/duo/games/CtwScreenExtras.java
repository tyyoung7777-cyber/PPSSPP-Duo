package org.ppsspp.ppsspp.duo.games;

// Optional additions to CtwScreen, for screens that need more than their app object. The framework
// checks for them with instanceof; CtwScreen itself is unchanged.
final class CtwScreenExtras {
	private CtwScreenExtras() {}

	// Memory besides the app object: watched like it and handed over every poll.
	interface Watches {
		int[] extraAddresses();

		int[] extraSizes();

		// data is null while the range isn't readable yet (watches read null for a frame after
		// they're set): treat it as "wait".
		void onExtra(int index, byte[] data);
	}

	// Raw files from ROM.WAD, by name, read once (CtwHotwireArt.readFile does this).
	interface Files {
		String[] extraFiles();

		// data is null when the file isn't on the disc or couldn't be read.
		void onFile(String name, byte[] data);
	}
}
