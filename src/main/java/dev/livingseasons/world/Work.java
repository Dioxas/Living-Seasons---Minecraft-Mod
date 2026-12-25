package dev.livingseasons.world;

import dev.livingseasons.settings.Settings;

/**
 * The shared time budget. Every system asks {@link #hasTime} between small steps, so work that does not fit into this
 * tick waits. It also measures how long each system takes for /seasons debug.
 */
public final class Work {
	public enum System {
		COLUMNS, AVALANCHES, CATCH_UP, PILES, ROOFS, ICE_BREAKING, MELTWATER, ROOMS, BODY, FIRE
	}

	private static final int COUNT = System.values().length;
	private static final double SMOOTHING = 0.02;
	/** Nanoseconds a system gets even if the others used up the budget, so nothing ever stands still. */
	private static final long LEAST = 500_000;

	private static long spent;
	private static long budget;
	private static final long[] tick = new long[COUNT];
	private static final double[] average = new double[COUNT];
	private static final long[] worst = new long[COUNT];
	private static double totalAverage;
	private static long totalWorst;

	private Work() {
	}

	static void beginTick() {
		budget = (long) (Settings.TICK_BUDGET.get() * 1_000_000);
		spent = 0;
		java.util.Arrays.fill(tick, 0);
	}

	static void endTick() {
		long total = 0;
		for (int i = 0; i < COUNT; i++) {
			average[i] += (tick[i] - average[i]) * SMOOTHING;
			worst[i] = Math.max(worst[i], tick[i]);
			total += tick[i];
		}
		totalAverage += (total - totalAverage) * SMOOTHING;
		totalWorst = Math.max(totalWorst, total);
	}

	/** Books the time since the given start and returns the current time for the next step. */
	public static long book(System system, long start) {
		long now = java.lang.System.nanoTime();
		tick[system.ordinal()] += now - start;
		spent += now - start;
		return now;
	}

	/** True while a queue that started at the given moment may take another step. */
	static boolean hasTime(long start) {
		return spent + (java.lang.System.nanoTime() - start) < budget;
	}

	/** When work that started at the given moment has to stop: at the end of the budget times the factor, but never at once. */
	static long deadline(long start, double factor) {
		return start + Math.max(LEAST, (long) (budget * factor) - spent);
	}

	public static void resetStatistics() {
		java.util.Arrays.fill(average, 0);
		java.util.Arrays.fill(worst, 0);
		totalAverage = 0;
		totalWorst = 0;
	}

	public static double averageMillis(System system) {
		return average[system.ordinal()] / 1e6;
	}

	public static double worstMillis(System system) {
		return worst[system.ordinal()] / 1e6;
	}

	public static double averageMillis() {
		return totalAverage / 1e6;
	}

	public static double worstMillis() {
		return totalWorst / 1e6;
	}
}