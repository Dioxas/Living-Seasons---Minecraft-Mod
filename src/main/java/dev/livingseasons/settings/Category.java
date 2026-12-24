package dev.livingseasons.settings;

import java.util.Locale;

public enum Category {
	CALENDAR, CLIMATE, BODY, EFFECTS, HEAT_SOURCES, ROOMS, WIND, LEAVES, SNOW, AVALANCHES, ROOFS, ICE, BLIZZARDS,
	CROPS, ANIMALS, MELTWATER, SPRING_LIFE, FIRE, ITEMS, CLIENT, PERFORMANCE;

	public static final Category[] ALL = values();

	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	public String nameKey() {
		return "living_seasons.category." + key();
	}

	public static Category byKey(String key) {
		for (Category category : ALL) {
			if (category.key().equals(key)) {
				return category;
			}
		}
		return null;
	}
}