package dev.livingseasons.season;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FoliageTest {
	@Test
	void leavesFallOnlyAfterEveryTreeHasTurned() {
		for (double stages = 0; stages < 12; stages += 0.02) {
			for (double altitude = 0; altitude <= 1; altitude += 0.25) {
				if (stages >= 5 && Foliage.fallen(stages, altitude) > 0) {
					assertEquals(1, Foliage.colour(stages, 0), 1e-9, "valleys must have turned at " + stages);
				}
			}
		}
	}

	@Test
	void mountaintopsTurnFirstAndGrowLast() {
		assertTrue(Foliage.colour(5.6, 1) > Foliage.colour(5.6, 0));
		assertTrue(Foliage.regrown(1.2, 0) > Foliage.regrown(1.2, 1));
	}

	@Test
	void everyLeafIsFullInSummerAndBareInWinter() {
		for (double random = 0; random < 1; random += 0.05) {
			for (double altitude = 0; altitude <= 1; altitude += 0.25) {
				assertFalse(Foliage.isBare(4.5, altitude, random));
				assertTrue(Foliage.isBare(10.5, altitude, random));
				assertTrue(Foliage.isBare(0.1, altitude, random));
			}
		}
	}

	@Test
	void leavesAlreadyFallAtTheStartOfMidAutumn() {
		assertTrue(Foliage.fallen(7, 0) > 0.05);
	}

	@Test
	void patchesCoverTheWantedShare() {
		for (double share : new double[] {0.2, 0.5, 0.7}) {
			int inside = 0;
			for (int x = 0; x < 400; x++) {
				for (int z = 0; z < 400; z++) {
					inside += Foliage.patches(x, z, 10, 77) < share ? 1 : 0;
				}
			}
			assertEquals(share, inside / 160000.0, 0.08);
		}
	}

	@Test
	void midSummerHasNoAutumnColour() {
		assertEquals(0, Foliage.colour(3.5, 1), 1e-9);
	}

	@Test
	void randomNumbersAreStableAndEven() {
		double sum = 0;
		int count = 0;
		for (int x = -20; x < 20; x++) {
			for (int z = -20; z < 20; z++) {
				double random = Foliage.random(x, 70, z);
				assertEquals(random, Foliage.random(x, 70, z));
				assertTrue(random >= 0 && random < 1);
				sum += random;
				count++;
			}
		}
		assertEquals(0.5, sum / count, 0.05);
	}
}
