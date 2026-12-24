package dev.livingseasons.season;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.livingseasons.settings.Settings;
import org.junit.jupiter.api.Test;

class CalendarTest {
	private static final boolean[] ALL = {true, true, true, true};

	@Test
	void stagesChangeEverySixDays() {
		Calendar calendar = new Calendar(18);
		for (int day = 0; day < 72; day++) {
			assertEquals(Stage.ALL[day / 6], calendar.stage(), "day " + day);
			assertEquals(day % 18 + 1, calendar.dayInSeason());
			calendar.advance(Calendar.TICKS_PER_DAY, ALL);
		}
		assertEquals(Stage.EARLY_SPRING, calendar.stage());
		assertEquals(1, calendar.year());
	}

	@Test
	void lastTickOfTheYearRollsOver() {
		Calendar calendar = new Calendar(18);
		calendar.advance(72L * Calendar.TICKS_PER_DAY - 1, ALL);
		assertEquals(Stage.LATE_WINTER, calendar.stage());
		assertTrue(calendar.yearProgress() < 1);
		calendar.advance(1, ALL);
		assertEquals(Stage.EARLY_SPRING, calendar.stage());
		assertEquals(0, calendar.yearProgress(), 1e-9);
	}

	@Test
	void timeNeverRunsBackwards() {
		assertEquals(5, Calendar.elapsed(100, 105));
		assertTrue(Calendar.elapsed(20000, 1000) >= 0);
		assertEquals(5000, Calendar.elapsed(20000, 1000), "/time set day counts as waiting for the next day");
	}

	@Test
	void sleepingSkipsTheRestOfTheNight() {
		Calendar calendar = new Calendar(18);
		calendar.advance(13000, ALL);
		calendar.advance(Calendar.elapsed(13000, 24000), ALL);
		assertEquals(2, calendar.dayInSeason());
	}

	@Test
	void disabledSeasonsAreSkipped() {
		Calendar calendar = new Calendar(3);
		boolean[] noSummer = {true, false, true, true};
		calendar.advance(3L * Calendar.TICKS_PER_DAY, noSummer);
		assertEquals(Season.AUTUMN, calendar.season());
	}

	@Test
	void seasonLengthIsAMultipleOfThree() {
		assertEquals(3, Calendar.normaliseLength(1));
		for (int days = 3; days < 100; days++) {
			assertEquals(0, Calendar.normaliseLength(days) % 3);
		}
	}

	@Test
	void changingTheLengthKeepsTheStage() {
		Calendar calendar = new Calendar(18);
		calendar.set(Season.AUTUMN, 9, 0);
		Stage before = calendar.stage();
		calendar.setDaysPerSeason(36);
		assertEquals(before, calendar.stage());
	}

	@Test
	void dayLengthMapIsContinuousAndReversible() {
		for (double share : new double[] {0.1, 0.4, 0.5, 0.58, 0.9}) {
			double last = -1;
			for (int time = 0; time < 24000; time += 50) {
				double sky = DayLength.remap(time, share);
				assertTrue(sky > last);
				assertEquals(time, DayLength.unmap(sky, share), 1e-6);
				last = sky;
			}
			assertEquals(12000, DayLength.remap(24000 * share, share), 1e-6);
		}
	}

	@Test
	void daysAreLongestInMidSummer() {
		assertEquals(58, Settings.at(Settings.DAYLIGHT, 4.5 / 12), 1e-9);
		assertEquals(50, Settings.at(Settings.DAYLIGHT, 1.5 / 12), 1e-9);
		assertEquals(50, Settings.at(Settings.DAYLIGHT, 7.5 / 12), 1e-9);
		assertEquals(40, Settings.at(Settings.DAYLIGHT, 10.5 / 12), 1e-9);
	}

	@Test
	void yearCurvesNeverJump() {
		double last = Settings.at(Settings.AIR_TEMPERATURE, 0);
		for (int i = 1; i <= 7200; i++) {
			double now = Settings.at(Settings.AIR_TEMPERATURE, i / 7200.0);
			assertTrue(Math.abs(now - last) < 0.05);
			last = now;
		}
	}
}
