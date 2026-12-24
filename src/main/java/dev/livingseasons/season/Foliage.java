package dev.livingseasons.season;

import dev.livingseasons.settings.Settings;

/**
 * When leaves turn, fall and grow back. Pure functions of the date, the altitude and a stable random number per block,
 * shared by the server (leaf piles) and the client (what a tree looks like). Dates are stages, 0 to 12.
 */
public final class Foliage {
	public enum Look { FULL, SPARSE, TWIGS, BUDS }

	/** Altitude above sea level that counts as a mountaintop for trees. */
	private static final double MOUNTAIN = 90;

	private Foliage() {
	}

	/** 0 in the valleys, 1 on mountaintops. */
	public static double altitude(int y, int seaLevel) {
		return Math.clamp((y - seaLevel - 5) / MOUNTAIN, 0.0, 1.0);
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
		double start = from + span * 0.3 * (1 - altitude);
		return Math.clamp((stages - start) / (span * 0.7), 0.0, 1.0);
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

	public static Look look(double stages, double altitude, double random) {
		if (!Settings.LEAF_BARE.on()) {
			return Look.FULL;
		}
		if (stages >= Settings.LEAF_TURN_FROM.get()) {
			double gone = fallen(stages, altitude);
			if (gone >= 0.25 + random * 0.75) {
				return Look.TWIGS;
			}
			return gone > random * 0.6 ? Look.SPARSE : Look.FULL;
		}
		double grown = regrown(stages, altitude);
		if (grown >= 0.6 + random * 0.4) {
			return Look.FULL;
		}
		if (grown >= 0.35 + random * 0.3) {
			return Look.SPARSE;
		}
		return grown > random * 0.3 ? Look.BUDS : Look.TWIGS;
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
