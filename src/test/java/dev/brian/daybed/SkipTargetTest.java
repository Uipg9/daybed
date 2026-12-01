package dev.brian.daybed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.CsvSource;

class SkipTargetTest {
	@ParameterizedTest(name = "{0} -> {1}")
	@CsvSource({
		// daytime: skip to dusk the same day
		"0, 12542",
		"1000, 12542",
		"6000, 12542",
		"12541, 12542",
		// night (dusk onwards): skip to the next morning
		"12542, 24000",
		"18000, 24000",
		"23999, 24000",
		// later days keep the day count (moon phases stay right)
		"120000, 132542",
		"126000, 132542",
		"138000, 144000",
	})
	void skipsToNextDuskOrMorning(long totalTicks, long expected) {
		assertEquals(expected, SkipTarget.of(totalTicks));
	}

	@ParameterizedTest
	@ValueSource(longs = {0, 6000, 12541, 120000, 132541})
	void daytimeIsBeforeDusk(long totalTicks) {
		assertTrue(SkipTarget.isDaytime(totalTicks));
	}

	@ParameterizedTest
	@ValueSource(longs = {12542, 18000, 23999, 132542})
	void nightIsDuskOnwards(long totalTicks) {
		assertFalse(SkipTarget.isDaytime(totalTicks));
	}
}
