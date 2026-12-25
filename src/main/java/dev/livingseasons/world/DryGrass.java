package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.season.Climate;
import dev.livingseasons.season.Curves;
import dev.livingseasons.season.Foliage;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Grass in the sun dries out in summer. It starts in small patches that grow quickly in the first days of summer and
 * shrink again in autumn. Only this grass carries a fire.
 */
public final class DryGrass {
	private static final int PATCH = 10;
	private static final double FOLLOW_PER_DAY = 6;
	/** Chance per day that dry grass spreads to a neighbour outside the patches of this year. */
	private static final double CREEP_PER_DAY = 1.5;
	/** How far beyond its patches dry grass spreads, as a share of all grass. */
	private static final double FRINGE = 0.12;
	private static final double RAIN_PER_DAY = 0.35;
	private static final BlockPos.MutableBlockPos SIDE = new BlockPos.MutableBlockPos();

	private DryGrass() {
	}

	/** The share of open grass that should be dry on this date, 0 to 1. */
	public static double share(double year, Climate climate) {
		if (!Settings.DROUGHT.on() || !Settings.DRY_GROUND.on()) {
			return 0;
		}
		double thirst = switch (climate) {
			case TEMPERATE, HOT -> 1;
			case OCEAN -> 0.7;
			case COLD -> 0.5;
			case TROPICAL -> 0.2;
		};
		return Curves.window(year, 2.6, 3.4, 5.9, 7) * thirst * Settings.DRY_SHARE.get() / 100;
	}

	private static boolean belongs(double share, int x, int z) {
		// The edges fray a little, so patches do not look drawn with a compass.
		return share > 0 && Foliage.patches(x, z, PATCH, 77) + (Foliage.random(x, 5, z) - 0.5) * 0.12 < share;
	}

	/** One visit to open ground. */
	static void visit(ServerLevel level, LevelChunk chunk, BlockPos ground, BlockState state, Climate climate, boolean raining, double days, RandomSource random) {
		boolean dry = state.is(ModBlocks.DRY_GRASS);
		if (!dry && !state.is(Blocks.GRASS_BLOCK)) {
			return;
		}
		double share = share(SeasonView.SERVER.year, climate);
		days *= Settings.DRY_SPEED.get();
		if (dry) {
			if (raining ? random.nextDouble() < RAIN_PER_DAY * days
					: (share <= 0 || SeasonView.SERVER.stages() >= 5.9 && !belongs(share, ground.getX(), ground.getZ())) && random.nextDouble() < FOLLOW_PER_DAY * days) {
				set(level, chunk, ground, state, false);
			}
		} else if (share > 0 && !raining && (belongs(share, ground.getX(), ground.getZ()) ? random.nextDouble() < FOLLOW_PER_DAY * days
				: SeasonView.SERVER.stages() < 5.9 && belongs(share + FRINGE, ground.getX(), ground.getZ()) && random.nextDouble() < CREEP_PER_DAY * days && touchesDry(level, ground, random))) {
			set(level, chunk, ground, state, true);
		}
	}

	/** Sets a column to what the date alone says. */
	static void settle(ServerLevel level, LevelChunk chunk, BlockPos ground, BlockState state, Climate climate) {
		boolean dry = state.is(ModBlocks.DRY_GRASS);
		if ((dry || state.is(Blocks.GRASS_BLOCK)) && dry != belongs(share(SeasonView.SERVER.year, climate), ground.getX(), ground.getZ())) {
			set(level, chunk, ground, state, !dry);
		}
	}

	private static void set(ServerLevel level, LevelChunk chunk, BlockPos pos, BlockState state, boolean dry) {
		Edits.set(level, pos, (dry ? ModBlocks.DRY_GRASS : Blocks.GRASS_BLOCK).defaultBlockState().setValue(SnowyBlock.SNOWY, state.getValue(SnowyBlock.SNOWY)));
		chunk.markUnsaved();
	}

	private static boolean touchesDry(ServerLevel level, BlockPos pos, RandomSource random) {
		SIDE.setWithOffset(pos, Direction.Plane.HORIZONTAL.getRandomDirection(random));
		LevelChunk chunk = level.getChunkSource().getChunkNow(SIDE.getX() >> 4, SIDE.getZ() >> 4);
		return chunk != null && chunk.getBlockState(SIDE).is(ModBlocks.DRY_GRASS);
	}
}