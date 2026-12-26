package dev.livingseasons.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.livingseasons.settings.Settings;
import org.junit.jupiter.api.Test;

class BodyModelTest {
	private static BodyModel.Surroundings midWinter() {
		BodyModel.Surroundings s = new BodyModel.Surroundings();
		s.airByDay = -9;
		s.air = -9;
		return s;
	}

	private static BodyModel.Surroundings midday(double air) {
		BodyModel.Surroundings s = new BodyModel.Surroundings();
		s.airByDay = air;
		s.air = air;
		s.sun = true;
		return s;
	}

	/** Minutes until the body reaches the wanted temperature. */
	private static double minutes(BodyModel.Surroundings s, double from, double to) {
		double now = from;
		for (int second = 1; second < 7200; second++) {
			now = BodyModel.step(now, s, 1);
			if (to < from ? now <= to : now >= to) {
				return second / 60.0;
			}
		}
		return Double.POSITIVE_INFINITY;
	}

	@Test
	void midWinterDayTakesFiveMinutes() {
		assertEquals(5, minutes(midWinter(), 37, 34), 0.5);
	}

	@Test
	void mildColdTakesADegreeInTwoMinutes() {
		BodyModel.Surroundings s = midWinter();
		s.airByDay = s.air = 0;
		assertEquals(2, minutes(s, 37, 36), 0.1);
	}

	@Test
	void nightAndBlizzardTakeThree() {
		BodyModel.Surroundings night = midWinter();
		night.night = true;
		night.air -= 9;
		assertEquals(3, minutes(night, 37, 34), 0.5);
		BodyModel.Surroundings blizzard = midWinter();
		blizzard.blizzard = true;
		assertEquals(3, minutes(blizzard, 37, 34), 0.5);
	}

	@Test
	void earlyWinterSlowsButDoesNotKill() {
		BodyModel.Surroundings s = midWinter();
		s.airByDay = s.air = -4;
		s.night = true;
		s.air = -13;
		s.mildSeason = true;
		double target = BodyModel.target(s);
		assertTrue(target < 36 && target > 34, "target was " + target);
	}

	@Test
	void summerSunTakesEightMinutesInPlainsAndFourInDeserts() {
		assertEquals(8, minutes(midday(29), 37, 40), 0.8);
		assertEquals(4, minutes(midday(44), 37, 40), 0.5);
	}

	@Test
	void recoveryTakesAboutAMinute() {
		BodyModel.Surroundings mild = midday(15);
		assertEquals(1, minutes(mild, 34, 37), 0.1);
		assertEquals(1, minutes(mild, 40, 37), 0.1);
	}

	@Test
	void heatSources() {
		BodyModel.Surroundings s = midWinter();
		assertTrue(BodyModel.target(s) < 34);
		s.sources = 1;
		assertEquals(36, BodyModel.target(s));
		s.sources = 2;
		assertEquals(37, BodyModel.target(s));
		s.sources = 5;
		assertEquals(37, BodyModel.target(s));
		s.sources = 6;
		assertEquals(37.5, BodyModel.target(s));
		s.sources = 7;
		assertEquals(38, BodyModel.target(s));
		s.sources = 0;
		s.room = true;
		assertTrue(BodyModel.target(s) < 34);
		s.roomHeated = true;
		assertEquals(37, BodyModel.target(s));
	}

	@Test
	void coldRoomCoolsAtHalfSpeed() {
		BodyModel.Surroundings s = midWinter();
		double outside = 37 - BodyModel.step(37, s, 1);
		s.room = true;
		assertEquals(outside / 2, 37 - BodyModel.step(37, s, 1), 1e-9);
	}

	@Test
	void shadeWaterNightAndCoolers() {
		BodyModel.Surroundings plains = midday(29);
		plains.sun = false;
		assertEquals(37, BodyModel.target(plains));
		BodyModel.Surroundings desert = midday(44);
		desert.sun = false;
		assertEquals(38.3, BodyModel.target(desert), 1e-9);
		desert.cooled = true;
		assertEquals(37, BodyModel.target(desert));
		BodyModel.Surroundings swimmer = midday(44);
		swimmer.water = true;
		assertEquals(37, BodyModel.target(swimmer));
	}

	@Test
	void strawHatHalvesHeating() {
		BodyModel.Surroundings s = midday(29);
		double bare = BodyModel.step(37, s, 1) - 37;
		s.hat = true;
		assertEquals(bare / 2, BodyModel.step(37, s, 1) - 37, 1e-9);
	}

	@Test
	void effectsStartWhereTheDesignSays() {
		assertEquals(0, BodyModel.severity(Settings.COLD_MINING, 36.0, true));
		assertTrue(BodyModel.severity(Settings.COLD_MINING, 35.99, true) > 0);
		assertEquals(0, BodyModel.severity(Settings.COLD_WALKING, 35.5, true));
		assertTrue(BodyModel.severity(Settings.COLD_DAMAGE, 34.0, true) > 0);
		assertTrue(BodyModel.severity(Settings.COLD_IMMOBILE, 33.5, true) == 1);
		assertEquals(0, BodyModel.severity(Settings.HEAT_WALKING, 38.0, false));
		assertTrue(BodyModel.severity(Settings.HEAT_DAMAGE, 40.0, false) > 0);
		assertTrue(BodyModel.severity(Settings.HEAT_IMMOBILE, 40.5, false) == 1);
	}

	@Test
	void undergroundIsAlwaysSafe() {
		BodyModel.Surroundings s = midWinter();
		s.neutral = true;
		assertEquals(37, BodyModel.target(s));
	}

	@Test
	void switchesReturnToVanilla() {
		Settings.ACTIVE.set(Settings.BODY_COLD, 0);
		try {
			assertEquals(37, BodyModel.target(midWinter()));
			assertTrue(BodyModel.target(midday(44)) > 37);
		} finally {
			Settings.ACTIVE.set(Settings.BODY_COLD, 1);
		}
	}
}
