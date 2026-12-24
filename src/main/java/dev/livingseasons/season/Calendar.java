package dev.livingseasons.season;

/**
 * Pure calendar arithmetic. The position inside a season is an exact tick count, so stage boundaries never drift.
 * The class knows nothing about Minecraft, which keeps it unit-testable.
 */
public final class Calendar {
	public static final int TICKS_PER_DAY = 24000;
	public static final int STAGES = 3;

	private int season;
	private long ticks;
	private long year;
	private int daysPerSeason;

	public Calendar(int daysPerSeason) {
		this.daysPerSeason = normaliseLength(daysPerSeason);
	}

	/** Season length must be a multiple of three so that every stage has whole days. */
	public static int normaliseLength(int days) {
		return Math.max(STAGES, Math.round(days / (float) STAGES) * STAGES);
	}

	/**
	 * Ticks that passed between two readings of the world clock. A clock that was set backwards counts as moving
	 * forward to that time of day, so the calendar never runs in reverse.
	 */
	public static long elapsed(long previous, long now) {
		long delta = now - previous;
		return delta >= 0 ? delta : Math.floorMod(delta, (long) TICKS_PER_DAY);
	}

	public void restore(int season, long ticks, long year) {
		this.season = Math.floorMod(season, 4);
		this.ticks = Math.clamp(ticks, 0, seasonTicks() - 1);
		this.year = Math.max(0, year);
	}

	/** Changes the season length and keeps the relative position inside the season. */
	public void setDaysPerSeason(int days) {
		int wanted = normaliseLength(days);
		if (wanted != daysPerSeason) {
			double progress = seasonProgress();
			daysPerSeason = wanted;
			ticks = Math.min(seasonTicks() - 1, Math.round(progress * seasonTicks()));
		}
	}

	/** Moves the calendar forward. Disabled seasons are skipped; if all are disabled none are skipped. */
	public void advance(long elapsed, boolean[] enabled) {
		if (elapsed < 0) {
			throw new IllegalArgumentException("The calendar cannot run backwards");
		}
		boolean any = enabled[0] || enabled[1] || enabled[2] || enabled[3];
		ticks += elapsed;
		while (ticks >= seasonTicks()) {
			ticks -= seasonTicks();
			nextSeason();
		}
		if (any && !enabled[season]) {
			while (!enabled[season]) {
				nextSeason();
			}
			ticks = 0;
		}
	}

	private void nextSeason() {
		season++;
		if (season == 4) {
			season = 0;
			year++;
		}
	}

	public void set(Season season, int dayInSeason, long timeOfDay) {
		this.season = season.ordinal();
		this.ticks = Math.clamp((dayInSeason - 1L) * TICKS_PER_DAY + timeOfDay, 0, seasonTicks() - 1);
	}

	public long seasonTicks() {
		return (long) daysPerSeason * TICKS_PER_DAY;
	}

	public double seasonProgress() {
		return ticks / (double) seasonTicks();
	}

	/** 0.0 at the first tick of spring, approaching 1.0 at the end of winter. */
	public double yearProgress() {
		return (season + seasonProgress()) / 4.0;
	}

	public Season season() {
		return Season.ALL[season];
	}

	public Stage stage() {
		return Stage.of(season(), (int) (ticks * STAGES / seasonTicks()));
	}

	/** First day is 1. */
	public int dayInSeason() {
		return (int) (ticks / TICKS_PER_DAY) + 1;
	}

	public int daysPerSeason() {
		return daysPerSeason;
	}

	public long ticksInSeason() {
		return ticks;
	}

	public long year() {
		return year;
	}

	public long ticksToNextStage() {
		long stageTicks = seasonTicks() / STAGES;
		return stageTicks - ticks % stageTicks;
	}

	public long ticksToNextSeason() {
		return seasonTicks() - ticks;
	}
}
