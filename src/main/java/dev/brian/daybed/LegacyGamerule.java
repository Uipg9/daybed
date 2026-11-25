package dev.brian.daybed;

/**
 * The old "sleep" datapack library set {@code players_sleeping_percentage} to 101 to turn off
 * vanilla's night skip. Daybed needs vanilla's skip, so that exact value is put back to 100.
 */
public final class LegacyGamerule {
	public static final int OLD_LIBRARY_VALUE = 101;
	public static final int VANILLA_DEFAULT = 100;

	private LegacyGamerule() {
	}

	public static boolean shouldReset(int playersSleepingPercentage) {
		return playersSleepingPercentage == OLD_LIBRARY_VALUE;
	}
}
