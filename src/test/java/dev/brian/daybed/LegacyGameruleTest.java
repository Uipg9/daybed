package dev.brian.daybed;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LegacyGameruleTest {
	@ParameterizedTest(name = "{0} -> reset={1}")
	@CsvSource({ "101, true", "100, false", "50, false", "0, false", "102, false", "200, false" })
	void onlyTheOldLibraryValueIsReset(int value, boolean expected) {
		assertEquals(expected, LegacyGamerule.shouldReset(value));
	}
}
