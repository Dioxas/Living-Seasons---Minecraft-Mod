package dev.livingseasons.settings;

import static dev.livingseasons.settings.Settings.*;

import java.util.Locale;
import java.util.function.Consumer;

/** Built-in starting points. Each one is the default design plus a short list of changes. */
public enum Preset {
	LIVING_SEASONS(v -> { }),
	COZY(v -> off(v, BODY, AVALANCHES, ROOFS, WILDFIRES, ICICLE_FALLING, ICE_BREAKING, SNOWBALL_LAYER)),
	HARDCORE(v -> {
		v.set(BODY_COOLING_SPEED, 2);
		v.set(BODY_HEATING_SPEED, 2);
		v.set(HEAT_RADIUS, 6);
		v.set(COLD_DAMAGE.strength(), 2);
		v.set(HEAT_DAMAGE.strength(), 2);
		v.set(AIR_TEMPERATURE[1], 34);
		v.set(AIR_TEMPERATURE[3], -14);
		v.set(SNOW_SPEED, 1.75);
		v.set(BLIZZARD_CHANCE, 55);
		v.set(BLIZZARD_VISIBILITY, 16);
		v.set(AVALANCHE_BURY_COOLING, 8);
		v.set(ROOF_LAYERS, 16);
		v.set(ROOF_WARNING, 6);
		v.set(ICE_BREAK_TIME, 1);
		v.set(ICICLE_DAMAGE, 6);
		v.set(CROP_GROWTH[0], 1);
		v.set(CROP_GROWTH[1], 0.7);
		v.set(CROP_GROWTH[2], 0.4);
		v.set(BREEDING[3], 0.1);
		v.set(FIRE_SPREAD[1], 7);
		v.set(DROUGHT_DAYS, 1.5);
		v.set(BAG_DAYS, 0.5);
	}),
	VISUAL_ONLY(v -> off(v, BODY, AVALANCHES, ROOFS, WILDFIRES, ICICLE_FALLING, ICE_BREAKING, SNOWBALL_LAYER, CROPS, ANIMALS,
			MELTWATER, RIVERS, MUD, DROUGHT, PILE_SINK, FLOWERS, MUSHROOMS, SNOW_PATHS));

	private final Consumer<SettingValues> changes;

	Preset(Consumer<SettingValues> changes) {
		this.changes = changes;
	}

	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	public String nameKey() {
		return "living_seasons.preset." + key();
	}

	/** Overwrites the gameplay values and leaves the player's own client settings alone. */
	public void apply(SettingValues values) {
		for (Setting setting : Settings.all()) {
			if (!setting.isClient()) {
				values.set(setting, setting.defaultValue);
			}
		}
		changes.accept(values);
		if (this == VISUAL_ONLY) {
			values.set(PILE_SLOWDOWN, 0);
		}
	}

	public static Preset byKey(String key) {
		for (Preset preset : values()) {
			if (preset.key().equals(key)) {
				return preset;
			}
		}
		return null;
	}

	private static void off(SettingValues values, Setting... switches) {
		for (Setting setting : switches) {
			values.set(setting, 0);
		}
	}
}
