package dev.livingseasons.season;

import java.util.ArrayList;
import java.util.List;

import dev.livingseasons.settings.Settings;
import dev.livingseasons.world.DryGrass;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

/**
 * What the calendar says about today. Every line is worked out from the settings in force, so it never describes
 * something the player has switched off or changed.
 */
public final class Almanac {
	/** One line of the calendar: a key below "living_seasons.calendar." and what to fill in. */
	public record Line(String key, Object... values) {
	}

	/** A growth or breeding speed this close to 1 is not worth a line. */
	private static final double NOTICEABLE = 0.1;
	private static final double MID_WINTER = 10.5 / 12;

	public final List<Line> now = new ArrayList<>();
	public final List<Line> good = new ArrayList<>();
	public final List<Line> bad = new ArrayList<>();
	/** What each season does in this place, for good. */
	public final boolean[] works = new boolean[4];
	/** Key of the sentence that sums up the climate here. */
	public final String climate;
	/** Air temperature on the ground here, by day and by night. */
	public final double day;
	public final double night;

	/** The parts of the climate that never change during the year. */
	private final boolean snowyAllYear;
	private final boolean rains;
	private final boolean snows;
	private final boolean freezes;
	private final boolean green;
	private final Climate kind;

	public Almanac(double year, double daylight, Holder<Biome> biome, int y, int seaLevel) {
		double stages = Curves.wrap(year) * 12;
		kind = Climate.behaviour(biome);
		snowyAllYear = Climate.isSnowyAllYear(biome);
		rains = biome.value().hasPrecipitation();
		snows = snowyAllYear || kind.canSnow() && coldest(biome, y, seaLevel) < Settings.SNOW_BELOW.get();
		freezes = kind.canFreezeLakes() && !snowyAllYear && coldest(biome, y, seaLevel) < Settings.ICE_FREEZE_BELOW.get();
		// Dry, hot places have no trees that shed and no meadows that flower.
		green = kind != Climate.HOT || rains;
		works[0] = green && !snowyAllYear;
		works[1] = true;
		works[2] = green;
		works[3] = snows;
		climate = snowyAllYear ? "climate.snowy" : kind == Climate.HOT ? green ? "climate.hot" : "climate.desert" : kind == Climate.TROPICAL ? "climate.tropical"
				: !snows ? "climate.mild" : kind == Climate.COLD ? "climate.cold" : kind == Climate.OCEAN ? "climate.ocean" : "climate.temperate";
		day = Climate.airTemperature(year, biome, y, seaLevel);
		night = day - Settings.NIGHT_DROP.get();
		boolean snowing = snowyAllYear || snows && day < Settings.SNOW_BELOW.get();
		sky(year, daylight, snowing);
		if (green) {
			trees(stages);
		}
		snowAndWater(year, snowing);
		farming(year);
		animals(year);
		danger(year, daylight, snowing);
	}

	/** Air temperature here in the middle of winter. */
	private static double coldest(Holder<Biome> biome, int y, int seaLevel) {
		return Climate.airTemperature(MID_WINTER, biome, y, seaLevel);
	}

	private void sky(double year, double daylight, boolean snowing) {
		if (Settings.WEATHER.on()) {
			now.add(rains ? new Line(snowing ? "snow" : "rain", Math.round(Settings.at(Settings.RAIN, year))) : new Line("dry"));
			if (rains && Curves.window(year, 5.8, 6.8, 9, 10) > 0.3) {
				now.add(new Line("fog"));
			}
		}
		if (Settings.DAY_LENGTH.on()) {
			now.add(new Line("daylight", Math.round(daylight * 100)));
			if (daylight > 0.54) {
				good.add(new Line("long_days"));
			} else if (daylight < 0.46) {
				bad.add(new Line("long_nights"));
			}
		}
	}

	private void trees(double stages) {
		double low = 0;
		double high = 1;
		double fallen = Math.max(Foliage.fallen(stages, low), Foliage.fallen(stages, high));
		boolean autumn = stages >= Settings.LEAF_TURN_FROM.get();
		if (Settings.LEAF_BARE.on() && autumn && Foliage.fallen(stages, low) >= 1) {
			now.add(new Line("bare"));
		} else if (Settings.LEAF_BARE.on() && fallen > 0) {
			now.add(new Line("falling"));
		} else if (Foliage.colour(stages, high) > 0 && autumn) {
			now.add(new Line("turning"));
		} else if (Settings.LEAF_BARE.on() && !autumn && Foliage.regrown(stages, high) < 1) {
			now.add(new Line(Foliage.regrown(stages, low) > 0 ? "budding" : "bare"));
		}
		if (Foliage.blossom(stages, low) > 0.3 && Settings.BLOSSOM_CHANCE.get() > 0) {
			now.add(new Line("blossom"));
		}
		if (Settings.FLOWERS.on() && Curves.window(stages / 12, 0.8, 1.6, 3.2, 4.2) > 0.3) {
			now.add(new Line("flowers"));
		}
		if (Settings.MUSHROOMS.on() && Curves.window(stages / 12, 6, 6.5, 8.3, 9) > 0.3) {
			now.add(new Line("mushrooms"));
		}
		if (Settings.FIREFLIES.on() && Curves.window(stages / 12, 2.4, 3.5, 5.5, 6.4) > 0.3) {
			now.add(new Line("fireflies"));
		}
	}

	private void snowAndWater(double year, boolean snowing) {
		if (snowing && rains && kind.canSnow() && Settings.SNOW.on() && Settings.at(Settings.SNOWFALL, year) > 0) {
			now.add(new Line("snow_builds"));
		}
		boolean afterWinter = snows && Curves.window(year, 11, 11.5, 2, 2.5) > 0.5;
		if (!snowing && afterWinter && Settings.SNOW_MELTING.on()) {
			now.add(new Line("snow_melts"));
		}
		if (Settings.ICE.on() && freezes) {
			if (day < Settings.ICE_FREEZE_BELOW.get()) {
				now.add(new Line("freezing"));
			} else if (afterWinter && Curves.wrap(year) * 12 < 1.5) {
				now.add(new Line("thawing"));
			}
		}
		if (Settings.RIVERS.on() && Curves.window(year, 0.3, 1.2, 2, 3.2) > 0.5) {
			now.add(new Line("rivers"));
		}
		if (Settings.MUD.on() && rains && Curves.window(year, -0.5, 0.5, 2.5, 3.3) > 0.5) {
			now.add(new Line("mud"));
		}
		if (DryGrass.share(year, kind) > 0.05) {
			now.add(new Line("dry_grass"));
		}
	}

	private void farming(double year) {
		if (!Settings.CROPS.on()) {
			return;
		}
		double growth = Settings.at(Settings.CROP_GROWTH, year);
		if (day < Settings.SNOW_BELOW.get() && !Settings.CROPS_WINTER.on() || growth <= 0) {
			bad.add(new Line("crops_stop"));
			if (Settings.GREENHOUSE.on() && Settings.GREENHOUSE_GROWTH.get() > 0) {
				good.add(new Line("greenhouse"));
			}
		} else if (growth > 1 + NOTICEABLE) {
			good.add(new Line("crops_fast", number(growth)));
		} else if (growth < 1 - NOTICEABLE) {
			bad.add(new Line("crops_slow", number(growth)));
		}
		if (Curves.wrap(year) < 0.25 && Settings.PLANTING_BONUS.get() > 1) {
			good.add(new Line("planting", number(Settings.PLANTING_BONUS.get())));
		}
		if (Curves.window(year, 6, 6.4, 8.6, 9) > 0.3
				&& Settings.PUMPKIN_BONUS.get() + Settings.MELON_BONUS.get() + Settings.BERRY_BONUS.get() > 3) {
			good.add(new Line("harvest"));
		}
	}

	private void animals(double year) {
		if (!Settings.ANIMALS.on()) {
			return;
		}
		double breeding = Settings.at(Settings.BREEDING, year);
		if (breeding > 1 + NOTICEABLE) {
			good.add(new Line("breeding_fast", number(breeding)));
		} else if (breeding < 1 - NOTICEABLE) {
			bad.add(new Line("breeding_slow"));
		}
		if (Settings.BEES.on()) {
			if (Curves.window(year, 0, 0.8, 2.4, 3.2) > 0.5 && Settings.BEE_HONEY.get() > 1) {
				good.add(new Line("honey"));
			} else if (Curves.wrap(year) >= 0.75) {
				bad.add(new Line("bees_home"));
			}
		}
		if (Settings.HIBERNATION.on() && Curves.wrap(year) >= 0.75) {
			now.add(new Line("hibernation"));
		}
	}

	private void danger(double year, double daylight, boolean snowing) {
		if (Settings.BODY.on()) {
			if (Settings.BODY_COLD.on() && day < Settings.BODY_COMFORT_LOW.get()) {
				bad.add(new Line("cold"));
			} else if (Settings.BODY_COLD.on() && night < Settings.BODY_COMFORT_LOW.get()) {
				bad.add(new Line("cold_nights"));
			}
			if (Settings.BODY_HEAT.on()) {
				if (day > Settings.BODY_COMFORT_HIGH.get()) {
					bad.add(new Line("heat"));
				}
			}
		}
		if (Settings.WILDFIRES.on()) {
			double spread = Settings.at(Settings.FIRE_SPREAD, year);
			if (spread > 1.5) {
				bad.add(new Line("wildfires", number(spread)));
			} else if (spread < 0.3) {
				good.add(new Line("fire_safe"));
			}
		}
		if (Settings.DROUGHT.on() && Settings.DROUGHT_FARMLAND.on() && day > Settings.DROUGHT_WARM.get() + 4) {
			bad.add(new Line("drought"));
		}
		if (!snowing || !kind.canSnow() || !rains) {
			return;
		}
		if (Settings.AVALANCHES.on() && Settings.SNOW.on()) {
			bad.add(new Line("avalanches"));
		}
		if (Settings.ROOFS.on() && Settings.SNOW.on()) {
			bad.add(new Line("roofs"));
		}
		if (freezes && Settings.ICE.on() && Settings.ICE_BREAKING.on() && (Settings.ICE_THIN.on() || Settings.ICE_LAKE.on()) && day < Settings.ICE_FREEZE_BELOW.get()) {
			bad.add(new Line("thin_ice"));
		}
		if (Settings.BLIZZARDS.on() && Settings.BLIZZARD_CHANCE.get() > 0) {
			bad.add(new Line("blizzards"));
		}
	}

	/** At most one decimal, and none if it is a whole number. */
	public static String number(double value) {
		double rounded = Math.round(value * 10) / 10.0;
		return rounded == Math.rint(rounded) ? Long.toString((long) rounded) : Double.toString(rounded);
	}
}