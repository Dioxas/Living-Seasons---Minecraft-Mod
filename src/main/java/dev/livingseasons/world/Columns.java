package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.season.Calendar;
import dev.livingseasons.season.Climate;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;

/**
 * Visits random columns of ticking chunks, like vanilla's random ticks but only at the surface. Every slow change on
 * the surface happens during such a visit, with a chance that follows from how often a column is visited.
 */
public final class Columns {
	/** Each column gets a visit about this often, in ticks. */
	private static final double CYCLE = 2048;
	private static final int COLUMNS = 256;
	private static final int SAVE_AFTER = 6000;
	/** How far wind carries falling snow in a blizzard. */
	private static final int DRIFT = 4;
	/** Drifts of a blizzard may be this many layers higher than the snow beside them before they even out. */
	private static final int DRIFT_STEP = 2;
	private static final BlockPos.MutableBlockPos GROUND = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos ABOVE = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos CURSOR = new BlockPos.MutableBlockPos();
	/** Falls below 1 when there is more work than time, so that every chunk still gets its share. */
	private static double load = 1;
	private static boolean ranOut;

	private Columns() {
	}

	static void beginTick() {
		load = ranOut ? Math.max(0.02, load * 0.9) : Math.min(1, load + 0.01);
		ranOut = false;
	}

	/** Days of a 72-day year that one visit stands for. */
	static double daysPerVisit() {
		return CYCLE / (Calendar.TICKS_PER_DAY * Settings.COLUMN_SAMPLES.get() * load) * SnowModel.yearScale();
	}

	/** A block changed at the surface: snow around it may start to slide. */
	static void disturbed(BlockPos pos) {
		Avalanches.checkAround(pos.getX(), pos.getZ());
	}

	/** Runs once per ticking chunk and tick, next to vanilla's own random ticks. */
	public static void tick(ServerLevel level, LevelChunk chunk) {
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}
		if (!Work.columnsHaveTime()) {
			ranOut = true;
			return;
		}
		long start = System.nanoTime();
		RandomSource random = level.getRandom();
		double expected = COLUMNS / CYCLE * Settings.COLUMN_SAMPLES.get() * load;
		int visits = (int) expected + (random.nextDouble() < expected - (int) expected ? 1 : 0);
		for (int i = 0; i < visits; i++) {
			int at = random.nextInt(COLUMNS);
			visit(level, chunk, chunk.getPos().getBlockX(at & 15), chunk.getPos().getBlockZ(at >> 4), random, daysPerVisit());
		}
		Tracked tracked = chunk.getAttached(Tracked.TYPE);
		if (tracked != null) {
			Piles.tick(level, chunk, tracked, random);
			long total = SeasonView.SERVER.total;
			if (tracked.seen >= 0 && total - tracked.seen > SAVE_AFTER) {
				chunk.markUnsaved();
			}
			if (tracked.seen >= 0 && !CatchUp.isWaiting(chunk)) {
				tracked.seen = total;
			}
		}
		Work.book(Work.System.COLUMNS, start);
	}

	static Holder<Biome> biome(LevelChunk chunk, int x, int y, int z) {
		return chunk.getBiome(x, y, z);
	}

	/** Everything that can happen to one column. */
	public static void visit(ServerLevel level, LevelChunk chunk, int x, int z, RandomSource random, double days) {
		int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
		if (top < level.getMinY()) {
			return;
		}
		GROUND.set(x, top, z);
		ABOVE.set(x, top + 1, z);
		BlockState ground = chunk.getBlockState(GROUND);
		BlockState above = chunk.getBlockState(ABOVE);
		Holder<Biome> biome = biome(chunk, x, top + 1, z);
		double year = SeasonView.SERVER.year;
		double air = Climate.airTemperature(year, biome, top + 1, level.getSeaLevel());
		Climate climate = Climate.behaviour(biome);
		boolean raining = level.isRaining();
		boolean allYear = Climate.isSnowyAllYear(biome);

		if (climate.canSnow() || allYear || SnowCover.layers(above) > 0) {
			snow(level, chunk, x, z, air, raining && climate.canSnow() && biome.value().hasPrecipitation(), days, random);
		}

		FluidState fluid = ground.getFluidState();
		if (!fluid.isEmpty() || LakeIce.stage(ground) > 0) {
			water(level, chunk, ground, above, biome, climate, air, allYear, days, random);
			return;
		}
		if (ground.getBlock() instanceof LeavesBlock) {
			Piles.fall(level, chunk, ground, x, top, z, days, random);
			Plants.underTree(level, chunk, x, top, z, days, random);
			return;
		}
		if (Roofs.isRoof(ground)) {
			Roofs.icicles(level, chunk, x, top, z, air, days, random);
			if (SnowCover.layers(above) > 0) {
				Roofs.checkLoad(level, chunk, x, z);
			}
			return;
		}
		if (SnowCover.layers(above) == 0) {
			if (raining && Settings.MUD.on() && above.isAir() && level.isRainingAt(ABOVE)) {
				Mud.rain(level, chunk, GROUND, ground, days, random);
			}
			Plants.flowers(level, chunk, ABOVE, ground, above, air, days, random);
		}
	}

	private static void snow(ServerLevel level, LevelChunk chunk, int x, int z, double air, boolean falling, double days, RandomSource random) {
		boolean cold = air < Settings.SNOW_BELOW.get();
		if (cold && Settings.SNOW.on()) {
			if (falling) {
				int layers = roll(SnowModel.fall(SeasonView.SERVER.year, air) * days, random);
				if (layers > 0) {
					fall(level, chunk, x, z, layers, random);
				}
			}
			int depth = SnowCover.depth(chunk, x, z);
			if (depth > 1) {
				int settled = roll(SnowModel.settle(depth, air) * days, random);
				for (int i = Math.min(settled, depth - 1); i > 0; i--) {
					SnowCover.pick(level, chunk, x, z, true, 1, settled, random);
					SnowCover.remove(level, SnowCover.picked, SnowCover.pickedX, SnowCover.pickedZ, 1);
				}
			}
			return;
		}
		int melted = roll(SnowModel.melt(air) * days, random);
		for (int i = 0; i < melted; i++) {
			SnowCover.pick(level, chunk, x, z, true, 1, melted, random);
			int fromX = SnowCover.pickedX;
			int fromZ = SnowCover.pickedZ;
			LevelChunk from = SnowCover.picked;
			if (SnowCover.remove(level, from, fromX, fromZ, 1) == 0) {
				break;
			}
			Meltwater.melted(fromX, from.getHeight(Heightmap.Types.MOTION_BLOCKING, fromX & 15, fromZ & 15) + 1, fromZ);
		}
	}

	/** Drops snow on a column, or a little further downwind in a blizzard, where it gathers in front of obstacles. */
	private static void fall(ServerLevel level, LevelChunk chunk, int x, int z, int layers, RandomSource random) {
		SeasonView view = SeasonView.SERVER;
		boolean drifting = view.blizzard && Settings.BLIZZARD_DRIFTS.on();
		if (drifting) {
			double dx = view.windX();
			double dz = view.windZ();
			int height = SnowCover.surface(chunk, x, z, CURSOR);
			for (int step = 1; step <= DRIFT; step++) {
				int nextX = (int) Math.round(x + dx * step);
				int nextZ = (int) Math.round(z + dz * step);
				LevelChunk next = level.getChunkSource().getChunkNow(nextX >> 4, nextZ >> 4);
				if (next == null) {
					break;
				}
				int there = SnowCover.surface(next, nextX, nextZ, CURSOR);
				if (there >= height + 8 || !SnowCover.canHold(level, next, CURSOR)) {
					break;
				}
				chunk = next;
				x = nextX;
				z = nextZ;
				height = there;
			}
		}
		for (int i = 0; i < layers; i++) {
			SnowCover.pick(level, chunk, x, z, false, drifting ? DRIFT_STEP : 1, layers, random);
			if (SnowCover.add(level, SnowCover.picked, SnowCover.pickedX, SnowCover.pickedZ, 1, false) == 0) {
				break;
			}
			Avalanches.check(SnowCover.pickedX, SnowCover.pickedZ);
		}
	}

	private static void water(ServerLevel level, LevelChunk chunk, BlockState ground, BlockState above, Holder<Biome> biome, Climate climate,
			double air, boolean allYear, double days, RandomSource random) {
		if (biome.is(BiomeTags.IS_RIVER)) {
			if (ground.is(ModBlocks.RIVER_SWELL)) {
				Rivers.visit(level, chunk, GROUND, ground, days, random);
				return;
			}
			if (LakeIce.isPlainWater(ground)) {
				Rivers.visit(level, chunk, ABOVE, above, days, random);
			}
		} else if (ground.is(ModBlocks.RIVER_SWELL)) {
			Rivers.visit(level, chunk, GROUND, ground, days, random);
			return;
		}
		boolean mayFreeze = climate.canFreezeLakes() && !allYear;
		LakeIce.visit(level, chunk, GROUND, ground, air, mayFreeze, days, random);
		if (air > Settings.DROUGHT_WARM.get() && LakeIce.isPlainWater(ground)) {
			Drought.evaporate(level, chunk, GROUND, days, random);
		}
	}

	static int roll(double expected, RandomSource random) {
		int whole = (int) expected;
		return random.nextDouble() < expected - whole ? whole + 1 : whole;
	}
}
