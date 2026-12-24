package dev.livingseasons.world;

import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Collects melted layers at one drain spot per patch of land. Water only ever appears there, one source for every
 * eight layers, and only in a hollow that holds it.
 */
public final class Meltwater {
	private static final int PATCH = 8;
	/** How long "there is no hollow here" stays true, in ticks. */
	private static final int ASK_AGAIN = 6000;
	private static final int CACHE_LIMIT = 16384;
	private static final long NONE = Long.MIN_VALUE;
	private static final Long2LongOpenHashMap SPOTS = new Long2LongOpenHashMap();
	private static final LongArrayFIFOQueue QUEUE = new LongArrayFIFOQueue();
	private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos SIDE = new BlockPos.MutableBlockPos();
	private static long forgetAt;

	private Meltwater() {
	}

	static void clear() {
		SPOTS.clear();
		QUEUE.clear();
		forgetAt = 0;
	}

	/** One layer melted on top of this column. */
	static void melted(int x, int y, int z) {
		if (QUEUE.size() < Settings.QUEUE_LIMIT.whole()) {
			QUEUE.enqueue(BlockPos.asLong(x, y, z));
		}
	}

	public static int waiting() {
		return QUEUE.size();
	}

	static void tick(ServerLevel level) {
		if (QUEUE.isEmpty()) {
			return;
		}
		long start = System.nanoTime();
		long time = level.getGameTime();
		if (time >= forgetAt || SPOTS.size() > CACHE_LIMIT) {
			SPOTS.clear();
			forgetAt = time + ASK_AGAIN;
		}
		while (!QUEUE.isEmpty() && Work.hasTime(start)) {
			long from = QUEUE.dequeueLong();
			int x = BlockPos.getX(from);
			int y = BlockPos.getY(from);
			int z = BlockPos.getZ(from);
			LevelChunk here = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
			if (here == null) {
				continue;
			}
			if (!Settings.MELTWATER.on() || !drain(level, x, y, z)) {
				Mud.wet(level, here, AT.set(x, y - 1, z), here.getBlockState(AT));
			}
		}
		Work.book(Work.System.MELTWATER, start);
	}

	private static boolean drain(ServerLevel level, int x, int y, int z) {
		long patch = BlockPos.asLong(Math.floorDiv(x, PATCH), Math.floorDiv(y, PATCH), Math.floorDiv(z, PATCH));
		long spot = SPOTS.getOrDefault(patch, NONE + 1);
		if (spot == NONE) {
			return false;
		}
		if (spot == NONE + 1 || !isDrain(level, BlockPos.getX(spot), BlockPos.getY(spot), BlockPos.getZ(spot))) {
			spot = search(level, x, y, z);
			SPOTS.put(patch, spot);
			if (spot == NONE) {
				return false;
			}
		}
		AT.set(spot);
		LevelChunk chunk = level.getChunkAt(AT);
		Tracked tracked = Tracked.of(chunk);
		int layers = tracked.get(Tracked.DRAIN, AT) + 1;
		if (layers >= Settings.MELT_LAYERS.whole()) {
			tracked.put(Tracked.DRAIN, AT, 0);
			Edits.set(level, AT, Blocks.WATER.defaultBlockState());
			tracked.put(Tracked.WATER, AT, 1);
			SPOTS.remove(patch);
		} else {
			tracked.put(Tracked.DRAIN, AT, layers);
		}
		chunk.markUnsaved();
		return true;
	}

	/** The lowest hollow within reach, and the nearest of those. */
	private static long search(ServerLevel level, int x, int y, int z) {
		int reach = Settings.MELT_SEARCH.whole();
		long best = NONE;
		int bestY = Integer.MAX_VALUE;
		int bestDistance = Integer.MAX_VALUE;
		for (int dz = -reach; dz <= reach; dz++) {
			for (int dx = -reach; dx <= reach; dx++) {
				int distance = dx * dx + dz * dz;
				if (distance > reach * reach) {
					continue;
				}
				LevelChunk chunk = level.getChunkSource().getChunkNow(x + dx >> 4, z + dz >> 4);
				if (chunk == null) {
					continue;
				}
				int at = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx & 15, z + dz & 15) + 1;
				if (at > y || at < y - reach || at > bestY || at == bestY && distance >= bestDistance) {
					continue;
				}
				if (isDrain(level, x + dx, at, z + dz)) {
					best = BlockPos.asLong(x + dx, at, z + dz);
					bestY = at;
					bestDistance = distance;
				}
			}
		}
		return best;
	}

	/** An empty block under the open sky with a floor and four walls, so a source placed here cannot flow away. */
	private static boolean isDrain(ServerLevel level, int x, int y, int z) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
		if (chunk == null || chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) != y - 1
				|| !chunk.getBlockState(SIDE.set(x, y, z)).isAir()) {
			return false;
		}
		BlockState floor = chunk.getBlockState(SIDE.set(x, y - 1, z));
		if (floor.is(Tags.KEEPS_DRY) || !LakeIce.isPlainWater(floor) && !floor.isFaceSturdy(level, SIDE, Direction.UP)) {
			return false;
		}
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			SIDE.set(x + direction.getStepX(), y, z + direction.getStepZ());
			LevelChunk next = level.getChunkSource().getChunkNow(SIDE.getX() >> 4, SIDE.getZ() >> 4);
			if (next == null) {
				return false;
			}
			BlockState wall = next.getBlockState(SIDE);
			if (wall.is(Tags.KEEPS_DRY) || !LakeIce.isPlainWater(wall) && !wall.isFaceSturdy(level, SIDE, direction.getOpposite())) {
				return false;
			}
		}
		return true;
	}
}
