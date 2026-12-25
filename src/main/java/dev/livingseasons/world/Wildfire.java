package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.season.Climate;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Seasonal fire. Vanilla's scheduled fire ticks are the queue of the fire front; this class changes how eagerly they
 * spread, lets dry grass burn and keeps the number of fires per area under a cap.
 */
public final class Wildfire {
	/** Fires tick about every 35 ticks, so one window sees every burning block once. */
	private static final int WINDOW = 40;
	private static final int AREA_BITS = 5;
	private static final int TRIES = 3;
	/** Chance per tick of a fire to go out once the grass below it is burned, so the front moves on instead of filling the area. */
	private static final double BURNED_OUT = 0.25;
	private static Long2IntOpenHashMap now = new Long2IntOpenHashMap();
	private static Long2IntOpenHashMap before = new Long2IntOpenHashMap();
	private static long window;
	private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos BELOW = new BlockPos.MutableBlockPos();

	private Wildfire() {
	}

	static void clear() {
		now.clear();
		before.clear();
	}

	private static long area(BlockPos pos) {
		return BlockPos.asLong(pos.getX() >> AREA_BITS, 0, pos.getZ() >> AREA_BITS);
	}

	public static boolean applies(LevelReader reader) {
		return reader instanceof Level level && !level.isClientSide() && level.dimension() == Level.OVERWORLD && Settings.WILDFIRES.on();
	}

	/** Factor for every chance of fire to spread. 1 is vanilla. */
	public static double spread(LevelReader level, BlockPos pos) {
		if (!applies(level)) {
			return 1;
		}
		return isFull(pos) ? 0 : Settings.at(Settings.FIRE_SPREAD, SeasonView.SERVER.year);
	}

	private static boolean isFull(BlockPos pos) {
		long area = area(pos);
		return Math.max(now.get(area), before.get(area)) >= Settings.FIRE_CAP.whole();
	}

	/** How easily dry grass burns today: 0 not at all, 1 like paper. Green grass never burns. */
	static double dryness(ServerLevel level, BlockPos pos) {
		if (!Settings.DRY_GRASS.on() || level.isRainingAt(pos)) {
			return 0;
		}
		double dry = (Settings.at(Settings.FIRE_SPREAD, SeasonView.SERVER.year) - Settings.DRY_FROM.get()) / Math.max(0.1, Settings.DRY_FULL.get() - Settings.DRY_FROM.get());
		if (dry <= 0) {
			return 0;
		}
		// Grass that has dried out burns well from the first day; the peak of summer only adds to it.
		return Climate.behaviour(level.getBiome(pos)) == Climate.TROPICAL ? dry * 0.3 : Math.min(1.25, 0.5 + dry * 0.5);
	}

	/** Fire on dry or burned grass has its turn sooner than other fire. */
	public static int delay(Level level, BlockPos pos, int delay) {
		if (!applies(level) || !Settings.DRY_GRASS.on()) {
			return delay;
		}
		return isGrassFire(level.getBlockState(pos.below())) ? Math.max(2, (int) (delay / Settings.GRASS_FIRE_SPEED.get())) : delay;
	}

	private static boolean isGrassFire(BlockState ground) {
		return ground.is(ModBlocks.DRY_GRASS) || ground.is(ModBlocks.SCORCHED_GRASS);
	}

	/** Runs with every scheduled tick of a fire block. Returns true if the grass below is burned and the fire goes out. */
	public static boolean burn(ServerLevel level, BlockPos pos, RandomSource random) {
		if (!applies(level)) {
			return false;
		}
		long start = System.nanoTime();
		long current = level.getGameTime() / WINDOW;
		if (current != window) {
			window = current;
			Long2IntOpenHashMap old = before;
			before = now;
			now = old;
			now.clear();
		}
		BlockState ground = level.getBlockState(BELOW.set(pos.getX(), pos.getY() - 1, pos.getZ()));
		// A quick fire has several turns per window but is still one fire.
		if (!isGrassFire(ground) || random.nextDouble() * Settings.GRASS_FIRE_SPEED.get() < 1) {
			now.addTo(area(pos), 1);
		}
		double dry = dryness(level, pos);
		if (dry > 0) {
			if (ground.is(ModBlocks.DRY_GRASS) && random.nextDouble() * 100 < Settings.SCORCH_CHANCE.get()) {
				scorch(level, BELOW);
			}
			for (int i = 0; i < TRIES && !isFull(pos); i++) {
				if (random.nextDouble() * 100 < Settings.GRASS_FIRE_CHANCE.get() * dry) {
					spreadToGrass(level, pos, random);
				}
			}
		}
		Work.book(Work.System.FIRE, start);
		return ground.is(ModBlocks.SCORCHED_GRASS) && random.nextDouble() < BURNED_OUT;
	}

	private static void spreadToGrass(ServerLevel level, BlockPos pos, RandomSource random) {
		// Mostly downwind.
		int dx = (int) Math.round(random.nextInt(3) - 1 + SeasonView.SERVER.windX() * SeasonView.SERVER.windSpeed * 0.4);
		int dz = (int) Math.round(random.nextInt(3) - 1 + SeasonView.SERVER.windZ() * SeasonView.SERVER.windSpeed * 0.4);
		if (dx == 0 && dz == 0) {
			return;
		}
		for (int dy = 1; dy >= -1; dy--) {
			AT.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
			if (level.getChunkSource().getChunkNow(AT.getX() >> 4, AT.getZ() >> 4) == null) {
				return;
			}
			BlockState there = level.getBlockState(AT);
			if (!there.isAir() && !there.is(Tags.DRY_GRASS_FUEL)) {
				continue;
			}
			BELOW.set(AT.getX(), AT.getY() - 1, AT.getZ());
			if (level.getBlockState(BELOW).is(ModBlocks.DRY_GRASS) && !level.isRainingAt(AT)) {
				level.setBlockAndUpdate(AT, BaseFireBlock.getState(level, AT));
				return;
			}
		}
	}

	static void scorch(ServerLevel level, BlockPos grass) {
		if (Settings.SCORCHED.on()) {
			Edits.set(level, grass, ModBlocks.SCORCHED_GRASS.defaultBlockState());
			Plants.fertilise(level.getChunkAt(grass), grass);
		} else {
			Edits.set(level, grass, Blocks.DIRT.defaultBlockState());
		}
	}
}
