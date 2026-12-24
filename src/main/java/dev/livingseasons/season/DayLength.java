package dev.livingseasons.season;

/**
 * Remaps the 24,000-tick day so that daylight takes a different share of it. Real sunrise stays at tick 0; only the
 * speed of the sun changes. Vanilla daylight lasts from tick 0 to 12000 on the remapped clock.
 */
public final class DayLength {
	private static final double HALF = Calendar.TICKS_PER_DAY / 2.0;

	private DayLength() {
	}

	/** Converts a real time of day into the time of day the sky, mobs, beds and crops should use. */
	public static double remap(double timeOfDay, double daylightShare) {
		double share = Math.clamp(daylightShare, 0.05, 0.95);
		double day = Calendar.TICKS_PER_DAY * share;
		if (timeOfDay < day) {
			return timeOfDay * HALF / day;
		}
		return HALF + (timeOfDay - day) * HALF / (Calendar.TICKS_PER_DAY - day);
	}

	/** Inverse of {@link #remap}: the real time of day at which the sky shows the given time. */
	public static double unmap(double skyTime, double daylightShare) {
		double share = Math.clamp(daylightShare, 0.05, 0.95);
		double day = Calendar.TICKS_PER_DAY * share;
		if (skyTime < HALF) {
			return skyTime * day / HALF;
		}
		return day + (skyTime - HALF) * (Calendar.TICKS_PER_DAY - day) / HALF;
	}

	/** Remaps an absolute clock value and keeps the day number. */
	public static long remapAbsolute(long clock, double daylightShare) {
		long day = Math.floorDiv(clock, (long) Calendar.TICKS_PER_DAY);
		long time = Math.floorMod(clock, (long) Calendar.TICKS_PER_DAY);
		return day * Calendar.TICKS_PER_DAY + (long) remap(time, daylightShare);
	}
}
