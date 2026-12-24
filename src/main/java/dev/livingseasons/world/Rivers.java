package dev.livingseasons.world;

import dev.livingseasons.block.RiverSwellBlock;
import dev.livingseasons.registry.ModBlocks;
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

/** High water in spring: up to one block on top of the river, sloping down to nothing where the bank is low. */
final class Rivers {
	private static final int HIGHEST = 7;
	private static final double CHANGES_PER_DAY = 6;
	private static final BlockPos.MutableBlockPos SIDE = new BlockPos.MutableBlockPos();

	private Rivers() {
	}

	static int level(BlockState state) {
		return state.is(ModBlocks.RIVER_SWELL) ? state.getValue(RiverSwellBlock.AMOUNT) : 0;
	}

	/**
	 * One visit to a river column.
	 *
	 * @param pos the block above the river's own surface
	 */
	static void visit(ServerLevel level, LevelChunk chunk, BlockPos pos, BlockState state, double days, RandomSource random) {
		int now = level(state);
		if (now == 0 && !state.isAir()) {
			return;
		}
		int wanted = Settings.RIVERS.on() ? (int) Math.round(Settings.RIVER_HEIGHT.get() * Curves.window(SeasonView.SERVER.year, 0.3, 1.2, 2, 3.2)) : 0;
		if (now == 0 && wanted == 0) {
			return;
		}
		wanted = Math.min(wanted, supported(level, pos));
		if (wanted == now || random.nextDouble() >= CHANGES_PER_DAY * Settings.RIVER_SPEED.get() * days) {
			return;
		}
		int next = Settings.RIVERS.on() ? now + Integer.signum(wanted - now) : 0;
		Edits.set(level, pos, next == 0 ? Blocks.AIR.defaultBlockState() : ModBlocks.RIVER_SWELL.defaultBlockState().setValue(RiverSwellBlock.AMOUNT, next));
	}

	/** One step higher than the lowest water beside it, and nothing next to a bank the water would run over. */
	private static int supported(ServerLevel level, BlockPos pos) {
		int lowest = HIGHEST;
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			SIDE.setWithOffset(pos, direction);
			LevelChunk chunk = level.getChunkSource().getChunkNow(SIDE.getX() >> 4, SIDE.getZ() >> 4);
			if (chunk == null) {
				return 0;
			}
			BlockState side = chunk.getBlockState(SIDE);
			if (side.is(ModBlocks.RIVER_SWELL)) {
				lowest = Math.min(lowest, level(side) + 1);
			} else if (!side.isFaceSturdy(level, SIDE, direction.getOpposite())) {
				if (!LakeIce.isPlainWater(chunk.getBlockState(SIDE.move(Direction.DOWN)))) {
					return 0;
				}
				lowest = Math.min(lowest, 1);
			}
		}
		return lowest;
	}
}
