package dev.livingseasons.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SnowModelTest {
	@Test
	void plainsHoldEightToTwelveLayersInMidWinter() {
		double sum = 0;
		int count = 0;
		for (double stages = 10; stages < 11; stages += 0.1) {
			sum += SnowModel.expected(stages / 12, 0);
			count++;
		}
		double average = sum / count;
		assertTrue(average >= 8 && average <= 12, "average was " + average);
	}

	@Test
	void mountainsHoldConsiderablyMore() {
		assertTrue(SnowModel.expected(10.5 / 12, -8) > 1.4 * SnowModel.expected(10.5 / 12, 0));
	}

	@Test
	void nothingIsLeftInSummer() {
		assertEquals(0, SnowModel.expected(4.5 / 12, 0), 1e-9);
		assertEquals(0, SnowModel.expected(4.5 / 12, -8), 1e-9);
	}

	@Test
	void firstSnowFallsInLateAutumn() {
		assertEquals(0, SnowModel.expected(7.2 / 12, 0), 1e-9);
		assertTrue(SnowModel.expected(9.2 / 12, 0) > 0.2);
	}
}
