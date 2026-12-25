package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.season.Foliage;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Shallow water that melting snow leaves on level ground, with a rim of mud. It never flows and dries up again. */
final class Puddles {
	/** Blocks from the middle of one puddle to the next, roughly. */
	private static final int SIZE = 6;
	/** How much further the mud reaches than the water. */
	private static final double RIM = 0.12;
	private static final double DRY_PER_DAY = 0.3;
	private static final double HEAT = 0.12;
	private static final double FROST = 3;
	private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos GROUND = new BlockPos.MutableBlockPos();

	private Puddles() {
	}

	/** The last snow of this column has melted. Makes a puddle, mud or nothing, always the same in the same place. */
	static void melted(ServerLevel level, LevelChunk chunk, int x, int z) {
		int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
		BlockState ground = chunk.getBlockState(GROUND.set(x, top, z));
		BlockState there = chunk.getBlockState(AT.set(x, top + 1, z));
		if (!ground.is(Tags.HOLDS_PUDDLES) || !there.isAir() && !there.is(Tags.SNOW_BURIES)) {
			return;
		}
		double share = Settings.MELTWATER.on() && Settings.PUDDLES.on() ? Settings.PUDDLE_SHARE.get() / 100 : 0;
		double place = Foliage.patches(x, z, SIZE, 31);
		if (place < share && isLevel(level, x, top, z)) {
			Tracked tracked = Tracked.of(chunk);
			if (!there.isAir()) {
				tracked.setOriginal(AT, there);
			}
			Edits.set(level, AT, ModBlocks.PUDDLE.defaultBlockState());
			tracked.put(Tracked.PUDDLE, AT, 1);
			chunk.markUnsaved();
		} else if (place < share + RIM * Settings.MUD_SPREAD.get()) {
			Mud.make(level, chunk, GROUND, ground);
		}
	}

	/** Water would hang in the air beside a lower block. */
	private static boolean isLevel(ServerLevel level, int x, int top, int z) {
		for (Direction side : Direction.Plane.HORIZONTAL) {
			LevelChunk chunk = level.getChunkSource().getChunkNow(x + side.getStepX() >> 4, z + side.getStepZ() >> 4);
			if (chunk == null || chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x + side.getStepX() & 15, z + side.getStepZ() & 15) < top) {
				return false;
			}
		}
		return true;
	}

	/** One visit to a column with a puddle on it. */
	static void visit(ServerLevel level, LevelChunk chunk, BlockPos pos, double air, boolean raining, double days, RandomSource random) {
		Tracked tracked = chunk.getAttached(Tracked.TYPE);
		if (tracked == null || !tracked.has(Tracked.PUDDLE, pos)) {
			return;
		}
		double rate = air < Settings.ICE_FREEZE_BELOW.get() ? FROST : raining ? 0 : DRY_PER_DAY + HEAT * Math.max(0, air - 10);
		if (!Settings.PUDDLES.on() || !Settings.MELTWATER.on() || random.nextDouble() < rate * Settings.PUDDLE_DRYING.get() * days) {
			dry(level, chunk, tracked, pos);
		}
	}

	static void dry(ServerLevel level, LevelChunk chunk, Tracked tracked, BlockPos pos) {
		tracked.put(Tracked.PUDDLE, pos, 0);
		BlockState plant = tracked.takeOriginal(pos);
		Edits.set(level, pos, plant != null && plant.canSurvive(level, pos) ? plant : Blocks.AIR.defaultBlockState());
		chunk.markUnsaved();
	}
}