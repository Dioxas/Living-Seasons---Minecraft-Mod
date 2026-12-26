package dev.livingseasons.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SlidesTest {
	private static final int SIZE = 64;
	private static final int LIMIT = 100_000;

	private static final class Field implements Slides.Grid {
		final int[][] ground = new int[SIZE][SIZE];
		final int[][] snow = new int[SIZE][SIZE];

		private boolean inside(int x, int z) {
			return x >= 0 && z >= 0 && x < SIZE && z < SIZE;
		}

		@Override
		public int height(int x, int z) {
			return inside(x, z) ? ground[x][z] + snow[x][z] : Slides.UNKNOWN;
		}

		@Override
		public int loose(int x, int z, int enough) {
			return Math.min(enough, snow[x][z]);
		}

		@Override
		public int move(int fromX, int fromZ, int toX, int toZ, int amount) {
			snow[fromX][fromZ] -= amount;
			snow[toX][toZ] += amount;
			return amount;
		}

		@Override
		public boolean firm(int x, int z) {
			return true;
		}

		int total() {
			int sum = 0;
			for (int[] row : snow) {
				for (int layers : row) {
					sum += layers;
				}
			}
			return sum;
		}
	}

	private static int settle(Slides slides, Field field) {
		return settle(slides, field, 13, 13, 8);
	}

	private static int settle(Slides slides, Field field, int difference, int loose, int amount) {
		int moves = 0;
		int steps = 0;
		while (!slides.isEmpty()) {
			if (slides.step(field, difference, loose, amount, 0, LIMIT)) {
				moves++;
			}
			assertTrue(++steps < 5_000_000, "the queue must empty");
		}
		return moves;
	}

	@Test
	void twelveLayersHoldAndThirteenDropToFive() {
		Field field = new Field();
		Slides slides = new Slides();
		field.snow[30][30] = 12;
		slides.check(30, 30, LIMIT);
		assertEquals(0, settle(slides, field));
		field.snow[30][30] = 13;
		slides.check(30, 30, LIMIT);
		assertEquals(1, settle(slides, field));
		assertEquals(5, field.snow[30][30]);
	}

	@Test
	void smallStepsAndThinCoversLimitTheAmount() {
		Field field = new Field();
		field.snow[30][30] = 40;
		Slides slides = new Slides();
		slides.check(30, 30, LIMIT);
		settle(slides, field, 3, 1, 8);
		assertEquals(40, field.total());
		field = new Field();
		field.ground[30][30] = 200;
		field.snow[30][30] = 4;
		slides.check(30, 30, LIMIT);
		settle(slides, field, 13, 4, 8);
		assertEquals(1, field.snow[30][30]);
	}

	@Test
	void largePileSettlesWithoutLosingSnow() {
		Field field = new Field();
		field.snow[32][32] = 4000;
		Slides slides = new Slides();
		slides.check(32, 32, LIMIT);
		assertTrue(settle(slides, field) > 100);
		assertEquals(4000, field.total());
		for (int x = 1; x < SIZE - 1; x++) {
			for (int z = 1; z < SIZE - 1; z++) {
				if (field.snow[x][z] >= 13) {
					for (int dx = -1; dx <= 1; dx++) {
						for (int dz = -1; dz <= 1; dz++) {
							assertTrue(field.height(x, z) - field.height(x + dx, z + dz) < 13);
						}
					}
				}
			}
		}
	}

	@Test
	void cliffsKeepAThinCover() {
		Field field = new Field();
		for (int x = 0; x < 32; x++) {
			java.util.Arrays.fill(field.ground[x], 200);
			java.util.Arrays.fill(field.snow[x], 12);
		}
		Slides slides = new Slides();
		for (int z = 0; z < SIZE; z++) {
			slides.check(31, z, LIMIT);
		}
		assertEquals(0, settle(slides, field));
	}

	/** A hillside of two blocks per column that ends in a plain at x 24, with the same snow everywhere. */
	private static Field hillside(int layers) {
		Field field = new Field();
		for (int x = 0; x < SIZE; x++) {
			java.util.Arrays.fill(field.ground[x], Math.max(0, 24 - x) * 16);
			java.util.Arrays.fill(field.snow[x], layers);
		}
		return field;
	}

	private static int avalanche(Slides slides, Field field, int radius) {
		int moves = 0;
		int ticks = 0;
		while (!slides.isEmpty()) {
			slides.advance(field, LIMIT);
			for (int n = slides.running(); n > 0; n--) {
				moves += slides.flow(field, 1, 3, LIMIT) ? 1 : 0;
			}
			slides.step(field, 13, 13, 8, radius, LIMIT);
			assertTrue(++ticks < 100_000, "an avalanche must end");
		}
		return moves;
	}

	@Test
	void oneSlideThatSetsOffTheNextBringsDownTheSlope() {
		Field field = hillside(12);
		field.snow[10][32]++;
		int before = field.total();
		Slides slides = new Slides();
		slides.check(10, 32, LIMIT);
		assertTrue(avalanche(slides, field, 24) > 100);
		assertEquals(before, field.total());
		// Further down the debris already covers the slope.
		for (int x = 8; x < 20; x++) {
			for (int z = 28; z <= 36; z++) {
				assertTrue(field.snow[x][z] <= 3, "left on the slope at " + x + " " + z + ": " + field.snow[x][z]);
			}
		}
		// The debris is highest at the foot of the hill and gets lower towards the plain without a wall.
		assertTrue(field.snow[24][32] > 20, "at the foot: " + field.snow[24][32]);
		for (int x = 24; x < SIZE - 1; x++) {
			assertTrue(field.snow[x + 1][32] <= field.snow[x][32] + 2 && field.snow[x][32] - field.snow[x + 1][32] <= 3, "debris at " + x);
		}
	}

	@Test
	void flatGroundAndSwitchedOffAvalanchesOnlySlideInLumps() {
		Field field = hillside(12);
		field.snow[10][32]++;
		Slides slides = new Slides();
		slides.check(10, 32, LIMIT);
		assertEquals(0, avalanche(slides, field, 0));
		field = new Field();
		field.snow[32][32] = 500;
		slides.check(32, 32, LIMIT);
		assertEquals(0, avalanche(slides, field, 24));
	}

	@Test
	void queueRespectsItsLimit() {
		Slides slides = new Slides();
		for (int i = 0; i < 100; i++) {
			slides.check(i, 0, 10);
		}
		assertEquals(10, slides.size());
		slides.clear();
		assertFalse(!slides.isEmpty());
	}
}
