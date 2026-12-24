package dev.livingseasons.world;

import dev.livingseasons.season.Climate;
import dev.livingseasons.season.Curves;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/** What the seasons mean for animals: breeding, spawning, hibernation and bees. */
public final class Animals {
	private static final int CHECK_INTERVAL = 100;

	private Animals() {
	}

	private static boolean applies(Level level) {
		return Settings.ANIMALS.on() && !level.isClientSide() && level.dimension() == Level.OVERWORLD;
	}

	public static double breeding(Level level) {
		return applies(level) ? Settings.at(Settings.BREEDING, SeasonView.SERVER.year) : 1;
	}

	public static double spawns(Level level) {
		return applies(level) ? Settings.at(Settings.ANIMAL_SPAWNS, SeasonView.SERVER.year) : 1;
	}

	/** 1 in the middle of spring, when most babies are born. */
	public static double spring() {
		return Curves.window(SeasonView.SERVER.year, 0, 0.8, 2.4, 3.2);
	}

	public static boolean isBornYoung(Level level, RandomSource random) {
		return applies(level) && random.nextDouble() * 100 < Settings.BABY_CHANCE.get() * spring();
	}

	/** True while the ground here is frozen hard enough for animals to sleep. */
	private static boolean isWinter(Level level, BlockPos pos) {
		return Climate.airTemperature(SeasonView.SERVER.year, level.getBiome(pos), pos.getY(), level.getSeaLevel()) < Settings.SNOW_BELOW.get();
	}

	public static boolean isDormant(Mob mob) {
		Level level = mob.level();
		return applies(level) && Settings.HIBERNATION.on() && mob.is(Tags.HIBERNATES) && !mob.isInWater() && isWinter(level, mob.blockPosition());
	}

	/** Bees stay at home in winter, and more and more often through autumn. */
	public static boolean beesStayHome(Level level, BlockPos hive) {
		if (!applies(level) || !Settings.BEES.on()) {
			return false;
		}
		if (isWinter(level, hive)) {
			return true;
		}
		double autumn = Curves.window(SeasonView.SERVER.year, 6, 9, 11.5, 12.2) * 0.8;
		// The same answer for a while, so that bees do not turn back at the door.
		long slot = level.getGameTime() / (CHECK_INTERVAL * 6);
		return autumn > 0 && dev.livingseasons.season.Foliage.random(hive.getX(), (int) slot, hive.getZ()) < autumn;
	}

	/** Extra honey a returning bee brings in spring. */
	public static boolean bringsMoreHoney(Level level, RandomSource random) {
		return applies(level) && Settings.BEES.on() && random.nextDouble() < (Settings.BEE_HONEY.get() - 1) * spring();
	}
}
