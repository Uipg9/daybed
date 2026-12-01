package dev.brian.daybed;

/** Where a successful sleep skips the overworld clock to. Pure logic, works on total clock ticks. */
public final class SkipTarget {
	public static final long DAY_LENGTH = 24000L;
	/** Time of day when monsters start to spawn (vanilla's MONSTERS_BURN keyframe). */
	public static final long DUSK = 12542L;

	private SkipTarget() {
	}

	/** Daytime ({@code [0, DUSK)}) skips to dusk the same day; otherwise to the next morning. */
	public static long of(long totalTicks) {
		long dayStart = Math.floorDiv(totalTicks, DAY_LENGTH) * DAY_LENGTH;
		return isDaytime(totalTicks) ? dayStart + DUSK : dayStart + DAY_LENGTH;
	}

	/** True when the time of day is in {@code [0, DUSK)}, i.e. a skip from here goes to dusk. */
	public static boolean isDaytime(long totalTicks) {
		return Math.floorMod(totalTicks, DAY_LENGTH) < DUSK;
	}
}
