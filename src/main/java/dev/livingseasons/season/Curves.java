package dev.livingseasons.season;

/** Smooth, periodic functions of the year progress. Every system reads these instead of testing for a season. */
public final class Curves {
	private Curves() {
	}

	public static double smooth(double t) {
		t = Math.clamp(t, 0.0, 1.0);
		return t * t * (3 - 2 * t);
	}

	/** Smooth step from 0 to 1 while x goes from a to b. */
	public static double ramp(double x, double a, double b) {
		return smooth((x - a) / (b - a));
	}

	public static double lerp(double t, double a, double b) {
		return a + (b - a) * t;
	}

	/** Blends four values, each reached exactly at the middle of its season. */
	public static double seasonal(double year, double spring, double summer, double autumn, double winter) {
		double x = wrap(year) * 4 - 0.5;
		int from = (int) Math.floor(x);
		double t = smooth(x - from);
		return lerp(t, pick(from, spring, summer, autumn, winter), pick(from + 1, spring, summer, autumn, winter));
	}

	private static double pick(int index, double a, double b, double c, double d) {
		return switch (Math.floorMod(index, 4)) {
			case 0 -> a;
			case 1 -> b;
			case 2 -> c;
			default -> d;
		};
	}

	/**
	 * 0 outside the window, 1 inside it, with smooth edges. The window may wrap around the end of the year.
	 * All arguments are in stages: 0 is the start of Early Spring, 12 the end of Late Winter.
	 */
	public static double window(double year, double riseFrom, double riseTo, double fallFrom, double fallTo) {
		double x = wrap(year) * 12;
		double best = 0;
		for (int shift = -12; shift <= 12; shift += 12) {
			double at = x + shift;
			best = Math.max(best, Math.min(ramp(at, riseFrom, riseTo), 1 - ramp(at, fallFrom, fallTo)));
		}
		return best;
	}

	public static double wrap(double year) {
		return year - Math.floor(year);
	}
}
