package dev.livingseasons.world;

import dev.livingseasons.season.Curves;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;

/**
 * How fast snow builds up, settles and melts, in layers per day of a 72-day year. Live columns use the rates with a
 * dice roll; chunks that were unloaded use {@link #expected}, which adds the same rates up over the past year.
 */
public final class SnowModel {
	/** Layers per day while it snows on temperate plains in Mid Winter. */
	private static final double FALL = 6.4;
	/** Share of the snow that settles per day. Together with FALL this keeps plains at 8 to 12 layers in Mid Winter. */
	private static final double SETTLE = 0.16;
	private static final double MELT = 1.0;
	private static final double MELT_PER_DEGREE = 0.7;
	/** Once snow is switched off, what is left disappears within a few days even in frost. */
	private static final double MELT_SWITCHED_OFF = 8;
	private static final double DAYS = 72;
	private static final int STEPS = 144;

	private SnowModel() {
	}

	/** 1 on temperate plains in Mid Winter, less near the snow line and more in colder places. */
	static double coldness(double air) {
		return Math.clamp((Settings.SNOW_BELOW.get() - air) / 12, 0.2, 3.0);
	}

	static double fall(double year, double air) {
		return FALL * coldness(air) * Settings.at(Settings.SNOWFALL, year) * Settings.SNOW_SPEED.get();
	}

	static double settle(double depth, double air) {
		return SETTLE * depth / coldness(air) * Settings.SNOW_SETTLE.get();
	}

	static double melt(double air) {
		if (!Settings.SNOW_MELTING.on()) {
			return 0;
		}
		double rate = (MELT + MELT_PER_DEGREE * Math.max(0, air - Settings.SNOW_BELOW.get())) * Settings.SNOW_MELT_SPEED.get();
		return Settings.SNOW.on() ? rate : Math.max(rate, MELT_SWITCHED_OFF);
	}

	/** Rates are written for a 72-day year; shorter years run through them faster. */
	public static double yearScale() {
		return DAYS / (4.0 * SeasonView.SERVER.daysPerSeason);
	}

	/**
	 * Average depth on this date for a place that is a fixed amount warmer or colder than temperate lowlands.
	 *
	 * @param offset difference to the temperate air temperature, in degrees
	 */
	public static double expected(double year, double offset) {
		double depth = 0;
		double days = DAYS / STEPS;
		for (int i = STEPS - 1; i >= 0; i--) {
			double at = Curves.wrap(year - i / (double) STEPS);
			double air = Settings.at(Settings.AIR_TEMPERATURE, at) + offset;
			if (air < Settings.SNOW_BELOW.get() && Settings.SNOW.on()) {
				depth += days * (fall(at, air) * Settings.at(Settings.RAIN, at) / 100 - settle(depth, air));
			} else {
				depth -= days * melt(air);
			}
			depth = Math.max(0, depth);
		}
		int max = Settings.SNOW_MAX.whole();
		return max > 0 ? Math.min(max, depth) : depth;
	}
}
