package dev.livingseasons.season;

import dev.livingseasons.LivingSeasons;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.Settings;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/** How a biome takes part in the seasons. Biome tags decide the group, so data packs can change it. */
public enum Climate {
	TEMPERATE, COLD, HOT, TROPICAL, OCEAN;

	private static final Climate[] ALL = values();
	public static final int COUNT = ALL.length;
	/** Vanilla's own limit between rain and snow, used to find biomes that are snowy all year. */
	private static final float SNOWY_BIOME = 0.15F;

	private final TagKey<Biome> tag = TagKey.create(Registries.BIOME, LivingSeasons.id("climate/" + name().toLowerCase(Locale.ROOT)));

	/** The group the biome belongs to. Biomes without a tag count as temperate. */
	public static Climate group(Holder<Biome> biome) {
		for (int i = 1; i < ALL.length; i++) {
			if (biome.is(ALL[i].tag)) {
				return ALL[i];
			}
		}
		return TEMPERATE;
	}

	/** The behaviour the player chose for the biome's group. */
	public static Climate behaviour(Holder<Biome> biome) {
		return behaviour(group(biome).ordinal());
	}

	public static Climate behaviour(int group) {
		return ALL[Settings.CLIMATE_BEHAVIOUR[group].whole()];
	}

	public boolean canSnow() {
		return this != HOT && this != TROPICAL;
	}

	public boolean canFreezeLakes() {
		return this == TEMPERATE || this == COLD;
	}

	public static boolean isSnowyAllYear(Holder<Biome> biome) {
		return biome.value().getBaseTemperature() < SNOWY_BIOME;
	}

	/** Daytime air temperature in °C, before weather, shade or shelter. */
	public static double airTemperature(double year, Holder<Biome> biome, int y, int seaLevel) {
		return airTemperature(year, group(biome).ordinal(), y, seaLevel);
	}

	/** The same for a climate group. */
	public static double airTemperature(double year, int group, int y, int seaLevel) {
		double strength = Settings.CLIMATE_STRENGTH[group].get() / 100.0;
		Setting[] air = Settings.AIR_TEMPERATURE;
		double temperature = Settings.at(air, year);
		if (strength != 1) {
			double mean = (air[0].get() + air[1].get() + air[2].get() + air[3].get()) / 4;
			temperature = mean + (temperature - mean) * strength;
		}
		temperature += Settings.CLIMATE_OFFSET[group].get();
		if (Settings.ALTITUDE.on() && y > seaLevel) {
			temperature -= (y - seaLevel) * Settings.ALTITUDE_DROP.get() / 100.0;
		}
		return temperature;
	}

	/** True if anything that falls from the sky here is snow right now. */
	public static boolean isSnowing(double year, Holder<Biome> biome, BlockPos pos, int seaLevel) {
		if (isSnowyAllYear(biome)) {
			return true;
		}
		return behaviour(biome).canSnow() && airTemperature(year, biome, pos.getY(), seaLevel) < Settings.SNOW_BELOW.get();
	}

	/** Seasonal replacement for the biome's own answer. */
	public static Biome.Precipitation precipitation(Level level, Holder<Biome> biome, BlockPos pos, Biome.Precipitation vanilla) {
		if (vanilla == Biome.Precipitation.NONE || level.dimension() != Level.OVERWORLD || !Settings.WEATHER.on()) {
			return vanilla;
		}
		return isSnowing(SeasonView.of(level).year, biome, pos, level.getSeaLevel()) ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
	}
}