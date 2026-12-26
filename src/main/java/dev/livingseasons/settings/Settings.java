package dev.livingseasons.settings;

import dev.livingseasons.season.Curves;
import dev.livingseasons.season.Season;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The settings registry: the only place where a gameplay number is defined. Files, commands, network sync, the
 * settings screen and SETTINGS.md are all generated from this list. Texts live in tools/lang/settings.tsv.
 */
public final class Settings {
	private static final List<Setting> LIST = new ArrayList<>();
	private static final Map<String, Setting> BY_ID = new LinkedHashMap<>();
	private static Category category;

	// ---- Calendar ----
	static { category = Category.CALENDAR; }
	public static final Setting SEASON_LENGTH = whole("calendar.season_length", 18, 3, 360, "days");
	public static final Setting START_SEASON = choice("calendar.start_season", 0, "spring", "summer", "autumn", "winter").nextWorldOnly();
	public static final Setting FREEZE_SEASON = toggle("calendar.freeze_season", false);
	public static final Setting[] SEASON_ENABLED = seasonalToggle("calendar.season_enabled", null);
	public static final Setting DAY_LENGTH = toggle("calendar.day_length", true);
	public static final Setting[] DAYLIGHT = seasonal("calendar.daylight", 50, 58, 50, 40, 10, 90, "percent", DAY_LENGTH);

	// ---- Climate ----
	static { category = Category.CLIMATE; }
	public static final Setting[] CLIMATE_BEHAVIOUR = climateChoices();
	public static final Setting[] CLIMATE_OFFSET = climates("climate.offset", 0, -8, 15, 6, 0, -60, 60, "celsius");
	public static final Setting[] CLIMATE_STRENGTH = climates("climate.season_strength", 100, 100, 100, 30, 70, 0, 200, "percent");
	public static final Setting[] AIR_TEMPERATURE = seasonal("climate.air_temperature", 13, 29, 11, -9, -60, 80, "celsius", null);
	public static final Setting ALTITUDE = toggle("climate.altitude", true);
	public static final Setting ALTITUDE_DROP = decimal("climate.altitude_drop", 9, 0, 60, "celsius_per_100").under(ALTITUDE);
	public static final Setting NIGHT_DROP = decimal("climate.night_drop", 9, 0, 60, "celsius");
	public static final Setting SNOW_BELOW = decimal("climate.snow_below", 3, -60, 60, "celsius");
	public static final Setting WEATHER = toggle("climate.weather", true);
	public static final Setting[] RAIN = seasonal("climate.rain", 32, 7, 42, 45, 0, 100, "percent", WEATHER);
	public static final Setting RAIN_MINUTES = decimal("climate.rain_length", 7.5, 0.5, 120, "minutes").under(WEATHER);
	public static final Setting[] THUNDER = seasonal("climate.thunder", 22, 30, 8, 1, 0, 100, "percent", WEATHER);
	public static final Setting[] SNOWFALL = seasonal("climate.snowfall", 0.5, 0, 0.6, 1, 0, 10, "times", WEATHER);

	// ---- Body temperature ----
	static { category = Category.BODY; }
	public static final Setting BODY = toggle("body.enabled", true);
	public static final Setting BODY_COLD = toggle("body.cold", true).under(BODY);
	public static final Setting BODY_HEAT = toggle("body.heat", true).under(BODY);
	public static final Setting BODY_NORMAL = decimal("body.normal", 37, 36, 38, "celsius").under(BODY);
	public static final Setting BODY_COOLING_SPEED = decimal("body.cooling_speed", 1, 0, 20, "times").under(BODY_COLD);
	public static final Setting BODY_HEATING_SPEED = decimal("body.heating_speed", 1, 0, 20, "times").under(BODY_HEAT);
	public static final Setting BODY_RECOVERY_SPEED = decimal("body.recovery_speed", 1, 0.05, 20, "times").under(BODY);
	public static final Setting BODY_COMFORT_LOW = decimal("body.comfort_low", 5, -60, 60, "celsius").under(BODY_COLD);
	public static final Setting BODY_COMFORT_HIGH = decimal("body.comfort_high", 27, -60, 100, "celsius").under(BODY_HEAT);
	public static final Setting BODY_NIGHT_COOLING = decimal("body.night_cooling", 1.6, 1, 10, "times").under(BODY_COLD);
	public static final Setting BODY_BLIZZARD_COOLING = decimal("body.blizzard_cooling", 1.6, 1, 10, "times").under(BODY_COLD);
	public static final Setting BODY_FREEZING_COOLING = decimal("body.freezing_effect", 1.5, 1, 10, "times").under(BODY_COLD);
	public static final Setting BODY_ROOM_COOLING = decimal("body.room_cooling", 0.5, 0, 1, "times").under(BODY_COLD);
	public static final Setting BODY_SHADE = decimal("body.shade_relief", 12, 0, 60, "celsius").under(BODY_HEAT);
	public static final Setting BODY_WATER = decimal("body.water_relief", 25, 0, 100, "celsius").under(BODY_HEAT);
	public static final Setting BODY_HOT_ROOM = decimal("body.hot_room", 38.3, 37, 42, "celsius").under(BODY_HEAT);
	public static final Setting BODY_RAIN = decimal("body.rain_chill", 5, 0, 60, "celsius").under(BODY);
	public static final Setting BODY_GRACE = decimal("body.mild_season_limit", 34.6, 25, 37, "celsius").under(BODY_COLD);
	public static final Setting UNDERGROUND = toggle("body.underground", true).under(BODY);
	public static final Setting UNDERGROUND_DEPTH = whole("body.underground_depth", 16, 1, 128, "blocks").under(UNDERGROUND);

	// ---- Effects of cold and heat ----
	static { category = Category.EFFECTS; }
	public static final Effect COLD_MINING = effect("cold_mining", BODY_COLD, 36.0, 40, "percent", 100);
	public static final Effect COLD_HUNGER = effect("cold_hunger", BODY_COLD, 36.0, 0.05, "exhaustion", 5);
	public static final Effect COLD_WALKING = effect("cold_walking", BODY_COLD, 35.5, 30, "percent", 100);
	public static final Effect COLD_ATTACK_SPEED = effect("cold_attack_speed", BODY_COLD, 35.0, 35, "percent", 100);
	public static final Effect COLD_ATTACK_DAMAGE = effect("cold_attack_damage", BODY_COLD, 35.0, 35, "percent", 100);
	public static final Effect COLD_DAMAGE = effect("cold_damage", BODY_COLD, 34.0, 1, "health", 40);
	public static final Effect COLD_IMMOBILE = effect("cold_immobile", BODY_COLD, 33.5, 100, "percent", 100);
	public static final Effect COLD_DEATH = effect("cold_death", BODY_COLD, 33.5, 4, "health", 40);
	public static final Effect HEAT_WALKING = effect("heat_walking", BODY_HEAT, 38.0, 25, "percent", 100);
	public static final Effect HEAT_MINING = effect("heat_mining", BODY_HEAT, 38.0, 35, "percent", 100);
	public static final Effect HEAT_HUNGER = effect("heat_hunger", BODY_HEAT, 38.0, 0.06, "exhaustion", 5);
	public static final Effect HEAT_TUNNEL = effect("heat_tunnel", BODY_HEAT, 38.5, 100, "percent", 100);
	public static final Effect HEAT_NAUSEA = effect("heat_nausea", BODY_HEAT, 39.0, 60, "percent", 100);
	public static final Effect HEAT_GRAIN = effect("heat_grain", BODY_HEAT, 39.0, 100, "percent", 100);
	public static final Effect HEAT_DAMAGE = effect("heat_damage", BODY_HEAT, 40.0, 1, "health", 40);
	public static final Effect HEAT_IMMOBILE = effect("heat_immobile", BODY_HEAT, 40.5, 100, "percent", 100);
	public static final Effect HEAT_DEATH = effect("heat_death", BODY_HEAT, 40.5, 4, "health", 40);
	public static final Setting DAMAGE_INTERVAL = decimal("effects.damage_interval", 4, 0.5, 60, "seconds").under(BODY);
	public static final Setting DEATH_INTERVAL = decimal("effects.death_interval", 1, 0.5, 60, "seconds").under(BODY);

	// ---- Heat sources ----
	static { category = Category.HEAT_SOURCES; }
	public static final Setting HEAT_RADIUS = whole("heat.radius", 10, 1, 24, "blocks").heavyAbove(14);
	public static final Setting HEAT_NEEDED = whole("heat.sources_needed", 2, 1, 32, "sources");
	public static final Setting HEAT_ONE_SOURCE = decimal("heat.one_source", 36.0, 33, 37, "celsius");
	public static final Setting HEAT_HELD_TORCH = toggle("heat.held_torch", true);
	public static final Setting HEAT_ROOM = toggle("heat.room", true);
	public static final Setting HEAT_ROOM_NEEDED = whole("heat.room_sources_needed", 1, 1, 32, "sources").under(HEAT_ROOM);
	public static final Setting HEAT_SMALL_LIMIT = whole("heat.small_limit", 2, 0, 64, "sources");
	public static final Setting HEAT_OVERHEAT = toggle("heat.overheating", true);
	public static final Setting HEAT_OVERHEAT_FROM = whole("heat.overheat_from", 6, 2, 64, "sources").under(HEAT_OVERHEAT);
	public static final Setting HEAT_OVERHEAT_STEP = decimal("heat.overheat_step", 0.5, 0, 5, "celsius").under(HEAT_OVERHEAT);
	public static final Setting HEAT_ARMOUR = toggle("heat.armour_protection", false);
	public static final Setting HEAT_ARMOUR_PIECE = decimal("heat.armour_piece", 15, 0, 25, "percent").under(HEAT_ARMOUR);

	// ---- Rooms ----
	static { category = Category.ROOMS; }
	public static final Setting ROOMS = toggle("rooms.enabled", true);
	public static final Setting ROOM_SIZE = whole("rooms.max_size", 4096, 8, 32768, "blocks").under(ROOMS).heavyAbove(8192);
	public static final Setting ROOM_DOORS = toggle("rooms.open_doors_seal", true).under(ROOMS);
	public static final Setting ROOM_TRAPDOORS = toggle("rooms.open_trapdoors_seal", true).under(ROOMS);
	public static final Setting ROOM_FENCES = toggle("rooms.fences_leak", true).under(ROOMS);

	// ---- Wind ----
	static { category = Category.WIND; }
	public static final Setting WIND = toggle("wind.enabled", true);
	public static final Setting WIND_STRENGTH = decimal("wind.strength", 1, 0, 5, "times").under(WIND);
	public static final Setting WIND_CHANGE = decimal("wind.change", 8, 0.5, 240, "minutes").under(WIND);
	public static final Setting WIND_GUSTS = decimal("wind.gusts", 1, 0, 5, "times").under(WIND);
	public static final Setting WIND_FOREST = decimal("wind.forest_shelter", 1, 0, 1, "times").under(WIND);

	// ---- Leaves ----
	static { category = Category.LEAVES; }
	public static final Setting LEAF_COLOUR = toggle("leaves.colour", true);
	public static final Setting LEAF_BARE = toggle("leaves.bare", true);
	public static final Setting LEAF_PLACED = toggle("leaves.placed_fall", true).under(LEAF_BARE);
	public static final Setting LEAF_FALLING = toggle("leaves.falling", true);
	public static final Setting LEAF_EVERGREEN = toggle("leaves.evergreens", true);
	public static final Setting LEAF_MOUNTAIN = whole("leaves.mountain_height", 90, 10, 300, "blocks");
	public static final Setting LEAF_TURN_FROM = decimal("leaves.turn_from", 5, 0, 12, "stage").under(LEAF_COLOUR);
	public static final Setting LEAF_TURN_UNTIL = decimal("leaves.turn_until", 6.5, 0, 12, "stage").under(LEAF_COLOUR);
	public static final Setting LEAF_FALL_UNTIL = decimal("leaves.fall_until", 8.5, 0, 12, "stage").under(LEAF_BARE);
	public static final Setting LEAF_REGROW_FROM = decimal("leaves.regrow_from", 0.3, 0, 12, "stage").under(LEAF_BARE);
	public static final Setting LEAF_REGROW_UNTIL = decimal("leaves.regrow_until", 2.4, 0, 12, "stage").under(LEAF_BARE);
	public static final Setting PILES = toggle("leaves.piles", true);
	public static final Setting PILE_HEIGHT = whole("leaves.pile_height", 16, 1, 16, "layers").under(PILES);
	public static final Setting PILE_RATE = decimal("leaves.pile_rate", 1, 0, 20, "times").under(PILES);
	public static final Setting PILE_SPREAD = whole("leaves.spread", 7, 0, 16, "blocks").under(PILES);
	public static final Setting PILE_DRIFT = toggle("leaves.drift", true).under(PILES);
	public static final Setting PILE_DRIFT_SPEED = decimal("leaves.drift_speed", 1, 0, 20, "times").under(PILE_DRIFT).heavyAbove(8);
	public static final Setting PILE_RAIN_STOPS = toggle("leaves.rain_stops_drift", true).under(PILE_DRIFT);
	public static final Setting PILE_TRAIL = toggle("leaves.trail", true).under(PILES);
	public static final Setting PILE_TRAIL_INTERVAL = whole("leaves.trail_interval", 1, 1, 200, "ticks").under(PILE_TRAIL);
	public static final Setting PILE_TRAIL_LAYERS = whole("leaves.trail_layers", 16, 1, 16, "layers").under(PILE_TRAIL);
	public static final Setting PILE_TRAIL_STAYS = whole("leaves.trail_stays", 600, 0, 7200, "seconds").under(PILE_TRAIL);
	public static final Setting PILE_SINK = toggle("leaves.sinking", true).under(PILES);
	public static final Setting PILE_SLOWDOWN = decimal("leaves.slowdown", 25, 0, 90, "percent").under(PILES);
	public static final Setting PILE_SNOW = toggle("leaves.snow_buries", true).under(PILES);
	public static final Setting PILE_ROT = decimal("leaves.rot_speed", 1, 0, 20, "times").under(PILES);

	// ---- Snow ----
	static { category = Category.SNOW; }
	public static final Setting SNOW = toggle("snow.accumulation", true);
	public static final Setting SNOW_EVEN = toggle("snow.even", true).under(SNOW);
	public static final Setting SNOW_SPEED = decimal("snow.speed", 1, 0, 50, "times").under(SNOW).heavyAbove(10);
	public static final Setting SNOW_MAX = whole("snow.max_layers", 0, 0, 2000, "layers_unlimited").under(SNOW);
	public static final Setting SNOW_SETTLE = decimal("snow.settling", 1, 0, 20, "times").under(SNOW);
	public static final Setting SNOW_PATHS = toggle("snow.paths", true);
	public static final Setting SNOW_PATH_STEPS = whole("snow.path_steps", 12, 1, 200, "steps").under(SNOW_PATHS);
	public static final Setting SNOW_FOOTPRINTS = toggle("snow.footprints", true);
	public static final Setting SNOW_MELTING = toggle("snow.melting", true);
	public static final Setting SNOW_MELT_SPEED = decimal("snow.melt_speed", 1, 0.05, 50, "times").under(SNOW_MELTING).heavyAbove(10);

	// ---- Avalanches ----
	static { category = Category.AVALANCHES; }
	public static final Setting AVALANCHES = toggle("avalanches.enabled", true);
	public static final Setting AVALANCHE_DIFFERENCE = whole("avalanches.difference", 13, 2, 256, "layers").under(AVALANCHES);
	public static final Setting AVALANCHE_LOOSE = whole("avalanches.min_loose", 13, 1, 256, "layers").under(AVALANCHES);
	public static final Setting AVALANCHE_AMOUNT = whole("avalanches.amount", 8, 1, 64, "layers").under(AVALANCHES);
	public static final Setting AVALANCHE_SPEED = whole("avalanches.speed", 160, 1, 2048, "per_tick").under(AVALANCHES).heavyAbove(512);
	public static final Setting AVALANCHE_FLOW = toggle("avalanches.flow", true).under(AVALANCHES);
	public static final Setting AVALANCHE_RADIUS = whole("avalanches.radius", 24, 2, 64, "blocks").under(AVALANCHE_FLOW).heavyAbove(40);
	public static final Setting AVALANCHE_KEEP = whole("avalanches.keep", 1, 0, 64, "layers").under(AVALANCHE_FLOW);
	public static final Setting AVALANCHE_SLOPE = whole("avalanches.slope", 3, 2, 32, "layers").under(AVALANCHE_FLOW);
	public static final Setting AVALANCHE_LARGE = whole("avalanches.large_from", 40, 1, 10000, "layers").under(AVALANCHES);
	public static final Setting AVALANCHE_PUSH = decimal("avalanches.push", 0.18, 0, 2, "times").under(AVALANCHES);
	public static final Setting AVALANCHE_BURY = toggle("avalanches.burying", true).under(AVALANCHES);
	public static final Setting AVALANCHE_BURY_COOLING = decimal("avalanches.buried_cooling", 4, 1, 40, "times").under(AVALANCHE_BURY);
	public static final Setting SNOWBALL_LAYER = toggle("avalanches.snowball", true);
	public static final Setting SNOWBALL_CHANCE = decimal("avalanches.snowball_chance", 10, 0, 100, "percent").under(SNOWBALL_LAYER);

	// ---- Roof collapse ----
	static { category = Category.ROOFS; }
	public static final Setting ROOFS = toggle("roofs.enabled", true);
	public static final Setting ROOF_LAYERS = whole("roofs.layers", 24, 1, 1000, "layers").under(ROOFS);
	public static final Setting ROOF_DISTANCE = whole("roofs.support_distance", 4, 1, 12, "blocks").under(ROOFS);
	public static final Setting ROOF_WOOD = decimal("roofs.wood", 1, 0.1, 100, "times").under(ROOFS);
	public static final Setting ROOF_GLASS = decimal("roofs.glass", 1, 0.1, 100, "times").under(ROOFS);
	public static final Setting ROOF_STONE = decimal("roofs.stone", 2, 0.1, 100, "times").under(ROOFS);
	public static final Setting ROOF_OTHER = decimal("roofs.other", 1, 0.1, 100, "times").under(ROOFS);
	public static final Setting ROOF_DAMAGE = decimal("roofs.falling_damage", 1, 0, 40, "health").under(ROOFS);
	public static final Setting ROOF_MAX_DAMAGE = whole("roofs.max_damage", 40, 0, 200, "health").under(ROOFS);
	public static final Setting ROOF_WARNING = whole("roofs.warning", 12, 0, 600, "seconds").under(ROOFS);

	// ---- Lake ice ----
	static { category = Category.ICE; }
	public static final Setting ICE = toggle("ice.enabled", true);
	public static final Setting ICE_SPEED = decimal("ice.speed", 1, 0.05, 50, "times").under(ICE).heavyAbove(10);
	public static final Setting ICE_THIN = toggle("ice.thin", true).under(ICE);
	public static final Setting ICE_LAKE = toggle("ice.lake", true).under(ICE);
	public static final Setting ICE_DEEP = toggle("ice.deep", true).under(ICE);
	public static final Setting ICE_BREAKING = toggle("ice.breaking", true).under(ICE);
	public static final Setting ICE_BREAK_TIME = decimal("ice.break_time", 2, 0.25, 60, "seconds").under(ICE_BREAKING);
	public static final Setting ICE_THIN_ENTITIES = whole("ice.thin_entities", 1, 1, 64, "entities").under(ICE_BREAKING);
	public static final Setting ICE_LAKE_ENTITIES = whole("ice.lake_entities", 2, 1, 64, "entities").under(ICE_BREAKING);
	public static final Setting ICE_RADIUS = decimal("ice.radius", 5, 1, 16, "blocks").under(ICE_BREAKING);
	public static final Setting ICE_FREEZE_BELOW = decimal("ice.freeze_below", 0, -60, 60, "celsius").under(ICE);
	public static final Setting ICE_THAW_ABOVE = decimal("ice.thaw_above", 2, -60, 60, "celsius").under(ICE);
	public static final Setting ICE_SHORE = whole("ice.shore_distance", 32, 1, 64, "blocks").under(ICE).heavyAbove(40);

	// ---- Blizzards and icicles ----
	static { category = Category.BLIZZARDS; }
	public static final Setting BLIZZARDS = toggle("blizzards.enabled", true);
	public static final Setting BLIZZARD_CHANCE = decimal("blizzards.chance", 30, 0, 100, "percent").under(BLIZZARDS);
	public static final Setting BLIZZARD_STRENGTH = decimal("blizzards.strength", 1, 0.1, 5, "times").under(BLIZZARDS);
	public static final Setting BLIZZARD_VISIBILITY = whole("blizzards.visibility", 28, 4, 256, "blocks").under(BLIZZARDS);
	public static final Setting BLIZZARD_DRIFTS = toggle("blizzards.drifts", true).under(BLIZZARDS);
	public static final Setting ICICLES = toggle("icicles.enabled", true);
	public static final Setting ICICLE_SPEED = decimal("icicles.speed", 1, 0, 50, "times").under(ICICLES);
	public static final Setting ICICLE_LENGTH = whole("icicles.length", 3, 1, 3, "blocks").under(ICICLES);
	public static final Setting ICICLE_FALLING = toggle("icicles.falling", true).under(ICICLES);
	public static final Setting ICICLE_CHANCE = decimal("icicles.fall_chance", 25, 0, 100, "percent").under(ICICLE_FALLING);
	public static final Setting ICICLE_MAX_DAMAGE = whole("icicles.max_damage", 40, 0, 200, "health").under(ICICLE_FALLING);
	public static final Setting ICICLE_DAMAGE = decimal("icicles.damage", 3, 0, 40, "health").under(ICICLE_FALLING);

	// ---- Crops ----
	static { category = Category.CROPS; }
	public static final Setting CROPS = toggle("crops.enabled", true);
	public static final Setting[] CROP_GROWTH = seasonal("crops.growth", 1.5, 1, 0.6, 0.6, 0, 20, "times", CROPS);
	public static final Setting CROPS_WINTER = toggle("crops.winter_outdoors", false).under(CROPS);
	public static final Setting GREENHOUSE = toggle("crops.greenhouse", true).under(CROPS);
	public static final Setting GREENHOUSE_GLASS = toggle("crops.greenhouse_glass", true).under(GREENHOUSE);
	public static final Setting GREENHOUSE_HEAT = toggle("crops.greenhouse_heat", true).under(GREENHOUSE);
	public static final Setting GREENHOUSE_GROWTH = decimal("crops.greenhouse_growth", 1, 0, 20, "times").under(GREENHOUSE);
	public static final Setting HARVEST_BONUS = decimal("crops.early_harvest", 1.4, 1, 20, "times").under(CROPS);
	public static final Setting PUMPKIN_BONUS = decimal("crops.pumpkin_bonus", 2.5, 1, 20, "times").under(CROPS);
	public static final Setting MELON_BONUS = decimal("crops.melon_bonus", 2.5, 1, 20, "times").under(CROPS);
	public static final Setting BERRY_BONUS = decimal("crops.berry_bonus", 3, 1, 20, "times").under(CROPS);
	public static final Setting PLANTING_BONUS = decimal("crops.spring_planting", 1.25, 1, 20, "times").under(CROPS);

	// ---- Animals ----
	static { category = Category.ANIMALS; }
	public static final Setting ANIMALS = toggle("animals.enabled", true);
	public static final Setting[] BREEDING = seasonal("animals.breeding", 2, 1, 0.6, 0.3, 0, 20, "times", ANIMALS);
	public static final Setting[] ANIMAL_SPAWNS = seasonal("animals.spawns", 2, 1, 0.7, 0.4, 0, 20, "times", ANIMALS);
	public static final Setting BABY_CHANCE = decimal("animals.spring_babies", 35, 0, 100, "percent").under(ANIMALS);
	public static final Setting WHITE_COATS = toggle("animals.white_coats", true).under(ANIMALS);
	public static final Setting HIBERNATION = toggle("animals.hibernation", true).under(ANIMALS);
	public static final Setting BEES = toggle("animals.bees", true).under(ANIMALS);
	public static final Setting BEE_HONEY = decimal("animals.spring_honey", 1.5, 1, 5, "times").under(BEES);

	// ---- Snowmelt, mud and rivers ----
	static { category = Category.MELTWATER; }
	public static final Setting MELTWATER = toggle("meltwater.enabled", true);
	public static final Setting MELT_LAYERS = whole("meltwater.layers_per_source", 8, 1, 1000, "layers").under(MELTWATER);
	public static final Setting MELT_SEARCH = whole("meltwater.search_distance", 16, 1, 32, "blocks").under(MELTWATER).heavyAbove(20);
	public static final Setting PUDDLES = toggle("meltwater.puddles", true).under(MELTWATER);
	public static final Setting PUDDLE_SHARE = decimal("meltwater.puddle_share", 22, 0, 100, "percent").under(PUDDLES);
	public static final Setting PUDDLE_DRYING = decimal("meltwater.puddle_drying", 1, 0.05, 20, "times").under(PUDDLES);
	public static final Setting RIVERS = toggle("rivers.rise", true);
	public static final Setting RIVER_HEIGHT = whole("rivers.height", 7, 1, 7, "layers").under(RIVERS);
	public static final Setting RIVER_SPEED = decimal("rivers.speed", 1, 0.05, 20, "times").under(RIVERS);
	public static final Setting MUD = toggle("mud.enabled", true);
	public static final Setting MUD_SPREAD = decimal("mud.spread", 1, 0, 20, "times").under(MUD);
	public static final Setting MUD_DRYING = decimal("mud.drying", 1, 0.05, 20, "times").under(MUD);

	// ---- Spring life ----
	static { category = Category.SPRING_LIFE; }
	public static final Setting REGROWTH = toggle("life.regrowth", true);
	public static final Setting BLOSSOM = toggle("life.blossom", true);
	public static final Setting BLOSSOM_CHANCE = decimal("life.blossom_chance", 30, 0, 100, "percent").under(BLOSSOM);
	public static final Setting FLOWERS = toggle("life.flowers", true);
	public static final Setting FLOWER_SPEED = decimal("life.flower_speed", 1, 0, 50, "times").under(FLOWERS);
	public static final Setting FLOWER_DENSITY = whole("life.flower_density", 6, 1, 64, "per_area").under(FLOWERS);
	public static final Setting MUSHROOMS = toggle("life.mushrooms", true);
	public static final Setting MUSHROOM_SPEED = decimal("life.mushroom_speed", 1, 0, 50, "times").under(MUSHROOMS);
	public static final Setting MUSHROOM_DENSITY = whole("life.mushroom_density", 3, 1, 64, "per_area").under(MUSHROOMS);

	// ---- Fire and drought ----
	static { category = Category.FIRE; }
	public static final Setting WILDFIRES = toggle("fire.wildfires", true);
	public static final Setting[] FIRE_SPREAD = seasonal("fire.spread", 1, 4, 0.4, 0.1, 0, 20, "times", WILDFIRES);
	public static final Setting DRY_GRASS = toggle("fire.dry_grass", true).under(WILDFIRES);
	public static final Setting DRY_FROM = decimal("fire.dry_from", 1.5, 0, 20, "times").under(DRY_GRASS);
	public static final Setting DRY_FULL = decimal("fire.dry_full", 4, 0, 20, "times").under(DRY_GRASS);
	public static final Setting GRASS_FIRE_CHANCE = decimal("fire.grass_chance", 75, 0, 100, "percent").under(DRY_GRASS);
	public static final Setting GRASS_FIRE_SPEED = decimal("fire.grass_speed", 3, 1, 10, "times").under(DRY_GRASS).heavyAbove(6);
	public static final Setting SCORCH_CHANCE = decimal("fire.scorch_chance", 60, 0, 100, "percent").under(DRY_GRASS);
	public static final Setting FIRE_CAP = whole("fire.max_active", 160, 1, 4096, "per_area").under(WILDFIRES).heavyAbove(600);
	public static final Setting SCORCHED = toggle("fire.scorched_grass", true).under(WILDFIRES);
	public static final Setting SOIL_BONUS = decimal("fire.soil_bonus", 1.5, 1, 20, "times").under(SCORCHED);
	public static final Setting SOIL_DAYS = decimal("fire.soil_days", 18, 0.1, 360, "days").under(SCORCHED);
	public static final Setting SCORCH_RECOVERY = decimal("fire.recovery_days", 9, 0.1, 360, "days").under(SCORCHED);
	public static final Setting DROUGHT = toggle("drought.enabled", true);
	public static final Setting DRY_GROUND = toggle("drought.dry_grass", true).under(DROUGHT);
	public static final Setting DRY_SHARE = decimal("drought.dry_grass_share", 70, 0, 100, "percent").under(DRY_GROUND);
	public static final Setting DRY_SPEED = decimal("drought.dry_grass_speed", 1, 0.05, 20, "times").under(DRY_GROUND);
	public static final Setting DROUGHT_WARM = decimal("drought.warm_from", 20, -60, 60, "celsius").under(DROUGHT);
	public static final Setting DROUGHT_DAYS = decimal("drought.days", 3, 0.1, 100, "days").under(DROUGHT);
	public static final Setting DROUGHT_PONDS = toggle("drought.ponds", true).under(DROUGHT);
	public static final Setting DROUGHT_FARMLAND = toggle("drought.farmland", true).under(DROUGHT);
	public static final Setting DROUGHT_FARM_WATER = whole("drought.farmland_water", 2, 0, 4, "blocks").under(DROUGHT_FARMLAND);

	// ---- Items and machines ----
	static { category = Category.ITEMS; }
	public static final Setting COOLER = toggle("items.cooler", true);
	public static final Setting HEATER = toggle("items.heater", true);
	public static final Setting MACHINE_REDSTONE = toggle("items.machine_redstone", true);
	public static final Setting MACHINE_DELAY = decimal("items.machine_delay", 2, 0, 60, "seconds").under(MACHINE_REDSTONE);
	public static final Setting MACHINE_RANGE = whole("items.machine_range", 64, 1, 128, "blocks");
	public static final Setting FREEZING_BAG = toggle("items.freezing_bag", true);
	public static final Setting BAG_DAYS = decimal("items.bag_days", 1, 0.01, 100, "days").under(FREEZING_BAG);
	public static final Setting BAG_HELD = toggle("items.bag_held", true).under(FREEZING_BAG);
	public static final Setting BAG_REFREEZE = whole("items.bag_refreeze", 60, 1, 3600, "seconds").under(FREEZING_BAG);
	public static final Setting STRAW_HAT = toggle("items.straw_hat", true);
	public static final Setting HAT_HEATING = decimal("items.hat_heating", 0.5, 0, 1, "times").under(STRAW_HAT);
	public static final Setting WATER_FLASK = toggle("items.water_flask", true);
	public static final Setting FLASK_SIPS = whole("items.flask_sips", 4, 1, 64, "sips").under(WATER_FLASK);
	public static final Setting FLASK_COOLING = decimal("items.flask_cooling", 0.5, 0, 5, "celsius").under(WATER_FLASK);
	public static final Setting BOTTLE_COOLING = decimal("items.bottle_cooling", 0.25, 0, 5, "celsius");
	public static final Setting CALENDAR_ITEM = toggle("items.season_calendar", true);

	// ---- Client ----
	static { category = Category.CLIENT; }
	public static final Setting THERMOMETER = toggle("client.thermometer", true);
	public static final Setting THERMOMETER_ANCHOR = choice("client.thermometer_anchor", 3, "top_left", "top_right", "bottom_left", "bottom_right").under(THERMOMETER);
	public static final Setting THERMOMETER_X = whole("client.thermometer_x", 8, 0, 1000, "pixels").under(THERMOMETER);
	public static final Setting THERMOMETER_Y = whole("client.thermometer_y", 8, 0, 1000, "pixels").under(THERMOMETER);
	public static final Setting THERMOMETER_SCALE = decimal("client.thermometer_scale", 1, 0.5, 4, "times").under(THERMOMETER);
	public static final Setting THERMOMETER_UNIT = choice("client.temperature_unit", 0, "celsius", "fahrenheit");
	public static final Setting FROST_OVERLAY = decimal("client.frost_overlay", 100, 0, 100, "percent");
	public static final Setting HEAT_VISUALS = toggle("client.heat_visuals", true);
	public static final Setting HEAT_VISUALS_STRENGTH = decimal("client.heat_visuals_strength", 100, 0, 100, "percent").under(HEAT_VISUALS);
	public static final Setting GRASS_TINT = decimal("client.grass_tint", 100, 0, 100, "percent");
	public static final Setting BREATH = toggle("client.breath", true);
	public static final Setting HEAT_HAZE = toggle("client.heat_haze", true);
	public static final Setting FIREFLIES = toggle("client.fireflies", true);
	public static final Setting PETALS = toggle("client.petals", true);
	public static final Setting BLOWING_SNOW = toggle("client.blowing_snow", true);
	public static final Setting PARTICLE_AMOUNT = decimal("client.particle_amount", 100, 0, 400, "percent").heavyAbove(200);
	public static final Setting SOUND_VOLUME = decimal("client.sound_volume", 100, 0, 100, "percent");
	public static final Setting FOG = decimal("client.fog", 100, 0, 100, "percent");

	// ---- Performance ----
	static { category = Category.PERFORMANCE; }
	public static final Setting TICK_BUDGET = decimal("performance.tick_budget", 3, 0.25, 40, "milliseconds").heavyAbove(10);
	public static final Setting QUEUE_LIMIT = whole("performance.queue_limit", 65536, 1024, 1048576, "entries").heavyAbove(262144);
	public static final Setting COLUMN_SAMPLES = decimal("performance.column_samples", 1, 0.1, 10, "times").heavyAbove(3);
	public static final Setting CHUNKS_PER_SECOND = whole("performance.chunks_per_second", 60, 1, 1000, "chunks").heavyAbove(100);
	public static final Setting CATCH_UP = toggle("performance.catch_up", true);
	public static final Setting CHUNKS_PER_FRAME = whole("performance.chunks_per_frame", 2, 1, 64, "sections").heavyAbove(16).perPlayer();
	public static final Setting PARTICLE_CAP = whole("performance.particle_cap", 600, 0, 8000, "particles").heavyAbove(2000).perPlayer();

	/** The values in force right now: the world's own on a server, the server's on a client. */
	public static final SettingValues ACTIVE = new SettingValues();

	/** One effect of cold or heat: its switch, the body temperature where it starts and how strong it gets. */
	public record Effect(Setting enabled, Setting threshold, Setting strength, boolean fromThreshold) {
		/** Mild effects start just past their threshold, dangerous ones exactly at it. */
		public boolean active(double temperature, boolean cold) {
			double past = cold ? threshold.get() - temperature : temperature - threshold.get();
			return enabled.on() && (past > 0 || fromThreshold && past == 0);
		}
	}

	private Settings() {
	}

	public static List<Setting> all() {
		return Collections.unmodifiableList(LIST);
	}

	public static Setting byId(String id) {
		return BY_ID.get(id);
	}

	public static List<Setting> in(Category wanted) {
		return LIST.stream().filter(s -> s.category == wanted).toList();
	}

	/** Reads four per-season values as one smooth curve. */
	public static double at(Setting[] seasonal, double yearProgress) {
		return Curves.seasonal(yearProgress, seasonal[0].get(), seasonal[1].get(), seasonal[2].get(), seasonal[3].get());
	}

	private static Setting add(Setting setting) {
		if (BY_ID.put(setting.id, setting) != null) {
			throw new IllegalStateException("Duplicate setting " + setting.id);
		}
		LIST.add(setting);
		return setting;
	}

	private static Setting toggle(String id, boolean on) {
		return add(new Setting(LIST.size(), id, category, Setting.Type.SWITCH, on ? 1 : 0, 0, 1, "", List.of()));
	}

	private static Setting whole(String id, int value, int min, int max, String unit) {
		return add(new Setting(LIST.size(), id, category, Setting.Type.WHOLE, value, min, max, unit, List.of()));
	}

	private static Setting decimal(String id, double value, double min, double max, String unit) {
		return add(new Setting(LIST.size(), id, category, Setting.Type.DECIMAL, value, min, max, unit, List.of()));
	}

	private static Setting choice(String id, int value, String... options) {
		return add(new Setting(LIST.size(), id, category, Setting.Type.CHOICE, value, 0, options.length - 1, "", List.of(options)));
	}

	private static Setting[] seasonal(String id, double spring, double summer, double autumn, double winter, double min,
			double max, String unit, Setting parent) {
		double[] defaults = {spring, summer, autumn, winter};
		return Arrays.stream(Season.ALL)
				.map(s -> decimal(id + "." + s.key(), defaults[s.ordinal()], min, max, unit).under(parent))
				.toArray(Setting[]::new);
	}

	private static Setting[] seasonalToggle(String id, Setting parent) {
		return Arrays.stream(Season.ALL).map(s -> toggle(id + "." + s.key(), true).under(parent)).toArray(Setting[]::new);
	}

	private static final String[] CLIMATES = {"temperate", "cold", "hot", "tropical", "ocean"};

	private static Setting[] climateChoices() {
		String[] names = {"temperate", "cold", "hot", "tropical", "ocean"};
		Setting[] result = new Setting[names.length];
		for (int i = 0; i < names.length; i++) {
			result[i] = choice("climate.behaviour." + names[i], i, names);
		}
		return result;
	}

	private static Setting[] climates(String id, double a, double b, double c, double d, double e, double min, double max,
			String unit) {
		String[] names = {"temperate", "cold", "hot", "tropical", "ocean"};
		double[] defaults = {a, b, c, d, e};
		Setting[] result = new Setting[names.length];
		for (int i = 0; i < names.length; i++) {
			result[i] = decimal(id + "." + names[i], defaults[i], min, max, unit);
		}
		return result;
	}

	private static Effect effect(String name, Setting parent, double threshold, double strength, String unit, double max) {
		Setting enabled = toggle("effects." + name, true).under(parent);
		return new Effect(enabled,
				decimal("effects." + name + ".from", threshold, 30, 45, "celsius").under(enabled),
				decimal("effects." + name + ".strength", strength, 0, max, unit).under(enabled),
				name.endsWith("damage") && unit.equals("health") || name.endsWith("immobile") || name.endsWith("death"));
	}
}
