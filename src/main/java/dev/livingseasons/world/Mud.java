package dev.livingseasons.world;

import dev.livingseasons.block.ScorchedGrassBlock;
import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.season.Calendar;
import dev.livingseasons.season.Curves;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Soggy ground: rain and meltwater turn low spots to mud in spring, and the sun dries them again. */
public final class Mud {
	/** Chance per day of rain for one low spot. */
	private static final double WET_PER_DAY = 2.5;
	private static final double DRY_PER_DAY = 1.2;

	private Mud() {
	}

	/** 1 in the middle of spring, 0 from early summer to winter. */
	static double season() {
		return Curves.window(SeasonView.SERVER.year, -0.5, 0.5, 2.5, 3.3);
	}

	static void rain(ServerLevel level, LevelChunk chunk, BlockPos ground, BlockState state, double days, RandomSource random) {
		if (random.nextDouble() < WET_PER_DAY * season() * Settings.MUD_SPREAD.get() * days) {
			wet(level, chunk, ground, state);
		}
	}

	/** Makes this block soggy if it lies lower than its surroundings. */
	static void wet(ServerLevel level, LevelChunk chunk, BlockPos ground, BlockState state) {
		if (!Settings.MUD.on() || !state.is(Tags.GETS_MUDDY) || !isLow(level, ground)) {
			return;
		}
		Tracked.of(chunk).setOriginal(ground, state);
		Edits.set(level, ground, ModBlocks.SOGGY_GROUND.defaultBlockState());
		chunk.markUnsaved();
	}

	private static boolean isLow(ServerLevel level, BlockPos pos) {
		int higher = 0;
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			int x = pos.getX() + direction.getStepX() * 2;
			int z = pos.getZ() + direction.getStepZ() * 2;
			LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
			if (chunk == null) {
				return false;
			}
			int height = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
			if (height < pos.getY()) {
				return false;
			}
			if (height > pos.getY()) {
				higher++;
			}
		}
		return higher > 0;
	}

	/** Random tick of soggy ground. */
	public static void dry(ServerLevel level, BlockPos pos, RandomSource random) {
		if (Settings.MUD.on()) {
			if (level.isRainingAt(pos.above())) {
				return;
			}
			double perTick = ScorchedGrassBlock.RANDOM_TICK_INTERVAL / Calendar.TICKS_PER_DAY;
			if (random.nextDouble() >= DRY_PER_DAY * Settings.MUD_DRYING.get() * (1.2 - season()) * SnowModel.yearScale() * perTick) {
				return;
			}
		}
		restore(level, level.getChunkAt(pos), pos);
	}

	static void restore(ServerLevel level, LevelChunk chunk, BlockPos pos) {
		BlockState original = Tracked.of(chunk).takeOriginal(pos);
		Edits.set(level, pos, original == null ? Blocks.DIRT.defaultBlockState() : original);
		chunk.markUnsaved();
	}
}
