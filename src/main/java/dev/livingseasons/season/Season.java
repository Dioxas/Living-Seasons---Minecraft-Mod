package dev.livingseasons.season;

import java.util.Locale;

/** The four seasons, in calendar order. The ordinal is used as an index everywhere. */
public enum Season {
	SPRING, SUMMER, AUTUMN, WINTER;

	public static final Season[] ALL = values();

	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	public Season next() {
		return ALL[(ordinal() + 1) & 3];
	}
}
