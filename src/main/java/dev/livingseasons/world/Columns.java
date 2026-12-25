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
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;

/**
 * Visits every column of a chunk during its turn. Every slow change on the surface happens in such a visit, with a
 * chance that follows from the time since the last one.
 */
public final class Columns {
	private static final int COLUMNS = 256;
	/** Long absences are played in several rounds, so that snow, ice and patches can spread from their neighbours. One round is enough for the longest wait in {@link Turns}. */
	private static final double DAYS_PER_ROUND = 0.17;
	private static final int MOST_ROUNDS = 4;
	/** Any odd number walks through all 256 columns; this one jumps far enough to look random. */
	private static final int STRIDE = 167;
	/** How far wind carries falling snow in a blizzard. */
	private static final int DRIFT = 4;
	/** Drifts of a blizzard may be this many layers higher than the snow beside them before they even out. */
	private static final int DRIFT_STEP = 2;
	private static final BlockPos.MutableBlockPos GROUND = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos ABOVE = new BlockPos.MutableBlockPos();

	private Columns() {
	}

	/** A block changed at the surface: snow around it may start to slide. */
	static void disturbed(BlockPos pos) {
		Avalanches.checkAround(pos.getX(), pos.getZ());
	}

	/**
	 * Everything that happened on the surface of a chunk within the given number of ticks. It can stop when the time is
	 * up and go on in the next tick.
	 */
	static final class Turn {
		private double days;
		private int offset;
		private int visits;
		private int done;

		void start(ServerLevel level, long ticks) {
			double all = ticks / (double) Calendar.TICKS_PER_DAY * SnowModel.yearScale();
			int rounds = Math.clamp((int) Math.ceil(all / DAYS_PER_ROUND), 1, MOST_ROUNDS);
			days = all / rounds;
			visits = rounds * COLUMNS;
			done = 0;
		}

		/** Returns true once every column had all its visits. */
		boolean go(ServerLevel level, LevelChunk chunk, long deadline) {
			SnowCover.startTurn();
			RandomSource random = level.getRandom();
			while (done < visits) {
				if (done % COLUMNS == 0) {
					offset = random.nextInt(COLUMNS);
				}
				int at = done++ * STRIDE + offset & COLUMNS - 1;
				column(level, chunk, chunk.getPos().getBlockX(at & 15), chunk.getPos().getBlockZ(at >> 4), random, days);
				if (System.nanoTime() - deadline >= 0) {
					return done == visits;
				}
			}
			return true;
		}
	}

	static Holder<Biome> biome(LevelChunk chunk, int x, int y, int z) {
		return chunk.getBiome(x, y, z);
	}

	/** A single visit outside of a turn. */
	public static void visit(ServerLevel level, LevelChunk chunk, int x, int z, RandomSource random, double days) {
		SnowCover.startTurn();
		column(level, chunk, x, z, random, days);
	}

	/** Everything that can happen to one column. */
	private static void column(ServerLevel level, LevelChunk chunk, int x, int z, RandomSource random, double days) {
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

		if (above.is(ModBlocks.PUDDLE)) {
			Puddles.visit(level, chunk, ABOVE, air, raining, days, random);
			above = chunk.getBlockState(ABOVE);
		}
		if (climate.canSnow() || allYear || SnowCover.layers(above) > 0) {
			snow(level, chunk, x, z, air, raining && climate.canSnow() && biome.value().hasPrecipitation(), days, random);
		}

		FluidState fluid = ground.getFluidState();
		if (!fluid.isEmpty() || LakeIce.stage(ground) > 0) {
			water(level, chunk, ground, above, biome, climate, air, allYear, days, random);
			return;
		}
		if (ground.getBlock() instanceof LeavesBlock) {
			if (!Settings.LEAF_BARE.on()) {
				Piles.fall(level, chunk, ground, x, top, z, days, random);
			}
			Plants.underTree(level, chunk, x, top, z, days, random);
			beneath(level, chunk, x, z, climate, air, allYear, raining, days, random);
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
			DryGrass.visit(level, chunk, GROUND, ground, climate, raining && level.isRainingAt(ABOVE), days, random);
		}
	}

	/** What winter left on the ground below a tree goes away there too, although the leaves are back. Nothing new comes. */
	private static void beneath(ServerLevel level, LevelChunk chunk, int x, int z, Climate climate, double air, boolean allYear, boolean raining,
			double days, RandomSource random) {
		int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
		BlockState ground = chunk.getBlockState(GROUND.set(x, y, z));
		BlockState above = chunk.getBlockState(ABOVE.set(x, y + 1, z));
		if (above.is(ModBlocks.PUDDLE)) {
			Puddles.visit(level, chunk, ABOVE, air, raining, days, random);
		} else if (SnowCover.layers(above) > 0) {
			if (air >= Settings.SNOW_BELOW.get() || !Settings.SNOW.on()) {
				SnowCover.removeBelow(level, chunk, x, y + 1, z, roll(SnowModel.melt(air) * days, random));
			}
		} else if (above.is(Tags.SPREADING_FLOWERS)) {
			Plants.flowers(level, chunk, ABOVE, ground, above, air, days, random);
		}
		if (LakeIce.stage(ground) > 0) {
			LakeIce.visit(level, chunk, GROUND, ground, air, climate.canFreezeLakes() && !allYear, days, random);
		} else if (ground.is(ModBlocks.RIVER_SWELL)) {
			Rivers.visit(level, chunk, GROUND, ground, days, random);
		} else if (ground.is(ModBlocks.DRY_GRASS)) {
			DryGrass.visit(level, chunk, GROUND, ground, climate, raining, days, random);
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
			if (SnowCover.depth(from, fromX, fromZ) == 0) {
				Puddles.melted(level, from, fromX, fromZ);
			}
		}
	}

	/** Drops snow on a column, or a little further downwind in a blizzard, where it gathers in front of obstacles. */
	private static void fall(ServerLevel level, LevelChunk chunk, int x, int z, int layers, RandomSource random) {
		SeasonView view = SeasonView.SERVER;
		boolean drifting = view.blizzard && Settings.BLIZZARD_DRIFTS.on();
		if (drifting) {
			double dx = view.windX();
			double dz = view.windZ();
			int height = SnowCover.knownSurface(chunk, x, z);
			for (int step = 1; step <= DRIFT; step++) {
				int nextX = (int) Math.round(x + dx * step);
				int nextZ = (int) Math.round(z + dz * step);
				LevelChunk next = level.getChunkSource().getChunkNow(nextX >> 4, nextZ >> 4);
				if (next == null) {
					break;
				}
				int there = SnowCover.knownSurface(next, nextX, nextZ);
				if (there >= height + 8 || !SnowCover.holdsMore(level, next, nextX, nextZ)) {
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
