package dev.livingseasons.season;

import dev.livingseasons.settings.Settings;

/**
 * When leaves turn, fall and grow back. Pure functions of the date, the altitude and a stable random number per block,
 * shared by the server (leaf piles) and the client (what a tree looks like). Dates are stages, 0 to 12.
 */
public final class Foliage {
	/** Leaves in the valleys start to fall this part of the time later than on mountaintops. */
	private static final double VALLEY_DELAY = 0.1;

	private Foliage() {
	}

	/** 0 in the valleys, 1 on mountaintops. */
	public static double altitude(int y, int seaLevel) {
		return Math.clamp((y - seaLevel - 5) / Settings.LEAF_MOUNTAIN.get(), 0.0, 1.0);
	}

	/** The same number between 0 and 1 for the same block, every time and on every machine. */
	public static double random(int x, int y, int z) {
		long h = x * 3129871L ^ z * 116129781L ^ y * 42317861L;
		h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
		return ((h ^ h >>> 31) >>> 11) * 0x1.0p-53;
	}

	/** 0 green, 1 full autumn colour. Mountaintops turn first and valleys last. */
	public static double colour(double stages, double altitude) {
		if (!Settings.LEAF_COLOUR.on()) {
			return 0;
		}
		double from = Settings.LEAF_TURN_FROM.get();
		double span = Math.max(0.01, Settings.LEAF_TURN_UNTIL.get() - from);
		if (stages >= from) {
			double start = from + span * 0.45 * (1 - altitude);
			return Curves.ramp(stages, start, start + span * 0.55);
		}
		return Settings.LEAF_BARE.on() ? 0 : 1 - regrown(stages, altitude);
	}

	/** 0 before the first leaf falls, 1 when the tree is bare. Never starts before every tree has turned. */
	public static double fallen(double stages, double altitude) {
		double from = Math.max(Settings.LEAF_TURN_FROM.get(), Settings.LEAF_TURN_UNTIL.get());
		if (stages < from) {
			return 0;
		}
		double span = Math.max(0.01, Settings.LEAF_FALL_UNTIL.get() - from);
		double start = from + span * VALLEY_DELAY * (1 - altitude);
		return Math.clamp((stages - start) / (span * (1 - VALLEY_DELAY)), 0.0, 1.0);
	}

	/** 0 while bare, 1 with full leaves again. Valleys grow first and mountaintops last. */
	public static double regrown(double stages, double altitude) {
		double from = Settings.LEAF_REGROW_FROM.get();
		if (!Settings.REGROWTH.on()) {
			return stages >= from ? 1 : 0;
		}
		double span = Math.max(0.01, Settings.LEAF_REGROW_UNTIL.get() - from);
		double start = from + span * 0.4 * altitude;
		return Math.clamp((stages - start) / (span * 0.6), 0.0, 1.0);
	}

	/** True if this block of leaves has fallen, or has not grown back yet. */
	public static boolean isBare(double stages, double altitude, double random) {
		if (!Settings.LEAF_BARE.on()) {
			return false;
		}
		return stages >= Settings.LEAF_TURN_FROM.get() ? fallen(stages, altitude) > random : regrown(stages, altitude) <= random;
	}

	/** A smooth pattern of patches about this many blocks wide. All values from 0 to 1 are about equally common. */
	public static double patches(int x, int z, int size, int seed) {
		double value = 0.75 * swell(x, z, size, seed) + 0.25 * swell(x, z, Math.max(2, size / 3), seed + 1);
		return Curves.ramp(value, 0.12, 0.88);
	}

	private static double swell(int x, int z, int size, int seed) {
		int cellX = Math.floorDiv(x, size);
		int cellZ = Math.floorDiv(z, size);
		double inX = Curves.ramp(Math.floorMod(x, size), 0, size);
		double inZ = Curves.ramp(Math.floorMod(z, size), 0, size);
		double north = Curves.lerp(inX, random(cellX, seed, cellZ), random(cellX + 1, seed, cellZ));
		double south = Curves.lerp(inX, random(cellX, seed, cellZ + 1), random(cellX + 1, seed, cellZ + 1));
		return Curves.lerp(inZ, north, south);
	}

	/** 0 to 1: how many of the blossoming trees' leaves are in flower. */
	public static double blossom(double stages, double altitude) {
		if (!Settings.BLOSSOM.on()) {
			return 0;
		}
		double late = altitude * 0.4;
		return Curves.window(stages / 12, 1 + late, 1.5 + late, 2.2 + late, 2.9 + late);
	}

	/** 1 for leaves that have just grown, 0 once they have their summer colour. */
	public static double youth(double stages, double altitude) {
		return stages >= Settings.LEAF_TURN_FROM.get() ? 0 : regrown(stages, altitude) * (1 - Curves.ramp(stages, 1.5 + altitude, 3.2 + altitude));
	}
}
