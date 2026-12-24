package dev.livingseasons.season;

import java.util.Locale;

/** Twelve stages of the year. They are used for display and commands; systems read smooth curves instead. */
public enum Stage {
	EARLY_SPRING, MID_SPRING, LATE_SPRING,
	EARLY_SUMMER, MID_SUMMER, LATE_SUMMER,
	EARLY_AUTUMN, MID_AUTUMN, LATE_AUTUMN,
	EARLY_WINTER, MID_WINTER, LATE_WINTER;

	public static final Stage[] ALL = values();

	public static Stage of(Season season, int part) {
		return ALL[season.ordinal() * 3 + Math.clamp(part, 0, 2)];
	}

	public Season season() {
		return Season.ALL[ordinal() / 3];
	}

	/** Early 0, Mid 1, Late 2. */
	public int part() {
		return ordinal() % 3;
	}

	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** Year progress at which this stage starts. */
	public double start() {
		return ordinal() / 12.0;
	}
}
