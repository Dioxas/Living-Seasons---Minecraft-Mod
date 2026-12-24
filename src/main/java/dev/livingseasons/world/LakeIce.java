package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Freezes open water from the shore towards the centre and thaws it again, one stage at a time. */
final class LakeIce {
	/** Air temperature below which lakes freeze, and above which they thaw. */
	private static final double FREEZE_BELOW = 0;
	private static final double THAW_ABOVE = 2;
	/** Chances per day of a 72-day year for one column. */
	private static final double ADVANCE = 5;
	private static final double THICKEN = 0.45;
	private static final double THAW = 1.6;
	private static final BlockPos.MutableBlockPos SIDE = new BlockPos.MutableBlockPos();

	private LakeIce() {
	}

	private static boolean anyStage() {
		return Settings.ICE_THIN.on() || Settings.ICE_LAKE.on() || Settings.ICE_DEEP.on();
	}

	static int stage(BlockState state) {
		return state.is(ModBlocks.THIN_ICE) ? 1 : state.is(ModBlocks.LAKE_ICE) ? 2 : state.is(Blocks.ICE) ? 3 : 0;
	}

	static BlockState state(int stage) {
		return switch (stage) {
			case 1 -> ModBlocks.THIN_ICE.defaultBlockState();
			case 2 -> ModBlocks.LAKE_ICE.defaultBlockState();
			case 3 -> Blocks.ICE.defaultBlockState();
			default -> Blocks.WATER.defaultBlockState();
		};
	}

	private static boolean isOn(int stage) {
		return stage == 0 || (stage == 1 ? Settings.ICE_THIN : stage == 2 ? Settings.ICE_LAKE : Settings.ICE_DEEP).on();
	}

	/** The next stage in the given direction that is switched on, or the same stage if there is none. */
	static int next(int stage, int direction) {
		for (int s = stage + direction; s >= 0 && s <= 3; s += direction) {
			if (isOn(s)) {
				return s;
			}
		}
		return stage;
	}

	static boolean isPlainWater(BlockState state) {
		return state.is(Blocks.WATER) && state.getFluidState().isSource();
	}

	/** One visit to a column whose highest block is water or ice. */
	static void visit(ServerLevel level, LevelChunk chunk, BlockPos pos, BlockState state, double air, boolean mayFreeze, double days, RandomSource random) {
		boolean cold = air < FREEZE_BELOW && mayFreeze && Settings.ICE.on() && anyStage();
		double speed = Settings.ICE_SPEED.get() * days;
		if (isPlainWater(state)) {
			if (cold && random.nextDouble() < ADVANCE * speed) {
				int distance = shoreDistance(level, pos);
				if (distance <= Settings.ICE_SHORE.whole()) {
					freeze(level, chunk, pos, next(0, 1), distance);
				}
			}
			return;
		}
		int stage = stage(state);
		if (stage == 0) {
			return;
		}
		Tracked tracked = chunk.getAttached(Tracked.TYPE);
		if (tracked == null || !tracked.has(Tracked.ICE, pos)) {
			return;
		}
		if (cold) {
			int thicker = next(stage, 1);
			if (thicker != stage && random.nextDouble() < THICKEN * speed && isClosed(level, pos)) {
				Edits.set(level, pos, state(thicker));
			}
		} else if ((air > THAW_ABOVE || !Settings.ICE.on() || !mayFreeze) && random.nextDouble() < THAW * (Settings.ICE.on() ? speed : Math.max(speed, days * 4))) {
			thaw(level, tracked, pos, next(stage, -1));
		}
	}

	static void freeze(ServerLevel level, LevelChunk chunk, BlockPos pos, int stage, int distance) {
		if (stage > 0 && Edits.set(level, pos, state(stage))) {
			Tracked.of(chunk).put(Tracked.ICE, pos, distance);
			chunk.markUnsaved();
		}
	}

	static void thaw(ServerLevel level, Tracked tracked, BlockPos pos, int stage) {
		Edits.set(level, pos, state(stage));
		if (stage == 0) {
			tracked.put(Tracked.ICE, pos, 0);
		}
	}

	/** 1 next to land, one more than the nearest ice otherwise, or a huge number in open water. */
	private static int shoreDistance(ServerLevel level, BlockPos pos) {
		int best = Integer.MAX_VALUE;
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			SIDE.setWithOffset(pos, direction);
			LevelChunk chunk = level.getChunkSource().getChunkNow(SIDE.getX() >> 4, SIDE.getZ() >> 4);
			if (chunk == null) {
				continue;
			}
			BlockState side = chunk.getBlockState(SIDE);
			if (side.getFluidState().isEmpty()) {
				Tracked tracked = chunk.getAttached(Tracked.TYPE);
				int distance = tracked == null ? 0 : tracked.get(Tracked.ICE, SIDE);
				if (distance > 0) {
					best = Math.min(best, distance + 1);
				} else if (!side.isAir()) {
					return 1;
				}
			}
		}
		return best;
	}

	/** Ice only gets thicker where no open water touches it, so the edge of the ice is always thin. */
	private static boolean isClosed(ServerLevel level, BlockPos pos) {
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			SIDE.setWithOffset(pos, direction);
			LevelChunk chunk = level.getChunkSource().getChunkNow(SIDE.getX() >> 4, SIDE.getZ() >> 4);
			if (chunk != null && isPlainWater(chunk.getBlockState(SIDE))) {
				return false;
			}
		}
		return true;
	}
}
