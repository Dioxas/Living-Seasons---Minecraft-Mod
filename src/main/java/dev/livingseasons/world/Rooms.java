package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Enclosed room detection with a cache that is only cleared where a relevant block changed. */
public final class Rooms {
	private static final int SEALED = 1 << 9;
	private static final int KNOWN = 1 << 10;
	private static final int FORGET_AFTER = 1200;
	private static final Direction[] DIRECTIONS = Direction.values();

	private static final Long2ObjectOpenHashMap<Room> BY_CELL = new Long2ObjectOpenHashMap<>();
	private static final List<Room> ROOMS = new ArrayList<>();
	/** Per block state: six bits for full faces, three for "blocks the way along this axis", one for sealing entirely. */
	private static final Reference2IntOpenHashMap<BlockState> SHAPES = new Reference2IntOpenHashMap<>();
	private static final Room OUTSIDE = new Room(false, new LongOpenHashSet(), new LongArrayList(), new LongArrayList(), new LongArrayList());

	private Rooms() {
	}

	/** World unloaded, tags reloaded or a room setting changed. */
	public static void clear() {
		BY_CELL.clear();
		ROOMS.clear();
		SHAPES.clear();
	}

	/** The room around this air block. Never null; look at {@link Room#enclosed}. */
	public static Room at(ServerLevel level, BlockPos pos) {
		if (!Settings.ROOMS.on() || isOpenToSky(level, pos.getX(), pos.getY(), pos.getZ())) {
			return OUTSIDE;
		}
		Room room = BY_CELL.get(pos.asLong());
		if (room == null) {
			long start = System.nanoTime();
			room = fill(level, pos);
			ROOMS.add(room);
			LongIterator cells = room.cells.iterator();
			while (cells.hasNext()) {
				BY_CELL.put(cells.nextLong(), room);
			}
			Work.book(Work.System.ROOMS, start);
		}
		room.lastUsed = level.getGameTime();
		return room;
	}

	/** Nothing above blocks movement, so this cannot be a room. */
	private static boolean isOpenToSky(ServerLevel level, int x, int y, int z) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
		return chunk == null || y > chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
	}

	private static Room fill(ServerLevel level, BlockPos start) {
		int limit = Settings.ROOM_SIZE.whole();
		LongOpenHashSet seen = new LongOpenHashSet();
		LongOpenHashSet shell = new LongOpenHashSet();
		LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
		LongArrayList small = new LongArrayList();
		LongArrayList large = new LongArrayList();
		LongArrayList coolers = new LongArrayList();
		BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
		seen.add(start.asLong());
		queue.enqueue(start.asLong());
		collect(level.getBlockState(start), start.asLong(), small, large, coolers);
		boolean enclosed = true;
		while (!queue.isEmpty()) {
			long cell = queue.dequeueLong();
			int x = BlockPos.getX(cell);
			int y = BlockPos.getY(cell);
			int z = BlockPos.getZ(cell);
			if (seen.size() > limit || isOpenToSky(level, x, y, z)) {
				enclosed = false;
				break;
			}
			int here = shape(level.getBlockState(next.set(x, y, z)));
			for (Direction direction : DIRECTIONS) {
				if ((here & 1 << direction.ordinal()) != 0) {
					continue;
				}
				next.set(x + direction.getStepX(), y + direction.getStepY(), z + direction.getStepZ());
				long key = next.asLong();
				if (seen.contains(key)) {
					continue;
				}
				if (level.isOutsideBuildHeight(next.getY()) || level.getChunkSource().getChunkNow(next.getX() >> 4, next.getZ() >> 4) == null) {
					enclosed = false;
					continue;
				}
				BlockState state = level.getBlockState(next);
				int there = shape(state);
				if ((there & (SEALED | 64 << direction.getAxis().ordinal())) != 0) {
					if (shell.add(key)) {
						collect(state, key, small, large, coolers);
					}
					continue;
				}
				seen.add(key);
				queue.enqueue(key);
				if (!shell.contains(key)) {
					collect(state, key, small, large, coolers);
				}
			}
		}
		return new Room(enclosed, seen, small, large, coolers);
	}

	private static void collect(BlockState state, long pos, LongArrayList small, LongArrayList large, LongArrayList coolers) {
		if (state.isAir()) {
			return;
		}
		byte kind = HeatSources.kind(state);
		if (kind == HeatSources.SMALL) {
			small.add(pos);
		} else if (kind == HeatSources.LARGE) {
			large.add(pos);
		} else if (state.is(ModBlocks.COOLER) && state.getValue(BlockStateProperties.LIT)) {
			coolers.add(pos);
		}
	}

	private static int shape(BlockState state) {
		if (state.isAir()) {
			return 0;
		}
		int flags = SHAPES.getInt(state);
		if (flags == 0) {
			flags = KNOWN | measure(state);
			SHAPES.put(state, flags);
		}
		return flags;
	}

	private static int measure(BlockState state) {
		Block block = state.getBlock();
		if (block instanceof DoorBlock) {
			return !state.getValue(BlockStateProperties.OPEN) || Settings.ROOM_DOORS.on() ? SEALED : 0;
		}
		if (block instanceof TrapDoorBlock) {
			return !state.getValue(BlockStateProperties.OPEN) || Settings.ROOM_TRAPDOORS.on() ? SEALED : 0;
		}
		if (state.is(Tags.ROOM_LEAKS)) {
			return Settings.ROOM_FENCES.on() ? 0 : SEALED;
		}
		if (state.is(Tags.ROOM_SEALS)) {
			return SEALED;
		}
		VoxelShape shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		if (shape.isEmpty()) {
			return 0;
		}
		if (Block.isShapeFullBlock(shape)) {
			return SEALED;
		}
		int flags = 0;
		for (Direction direction : DIRECTIONS) {
			if (Block.isFaceFull(shape, direction)) {
				flags |= 1 << direction.ordinal();
			}
		}
		for (Direction.Axis axis : Direction.Axis.values()) {
			if (coversAlong(shape, axis)) {
				flags |= 64 << axis.ordinal();
			}
		}
		return flags;
	}

	/** Looks along an axis: true if no gap is visible through the block. Works on a 16x16 grid of pixels. */
	private static boolean coversAlong(VoxelShape shape, Direction.Axis axis) {
		Direction.Axis u = axis == Direction.Axis.X ? Direction.Axis.Y : Direction.Axis.X;
		Direction.Axis v = axis == Direction.Axis.Z ? Direction.Axis.Y : Direction.Axis.Z;
		boolean[] covered = new boolean[256];
		int left = 256;
		for (AABB box : shape.toAabbs()) {
			for (int a = (int) Math.ceil(box.min(u) * 16 - 0.01); a < box.max(u) * 16 - 0.01; a++) {
				for (int b = (int) Math.ceil(box.min(v) * 16 - 0.01); b < box.max(v) * 16 - 0.01; b++) {
					if (a >= 0 && a < 16 && b >= 0 && b < 16 && !covered[a * 16 + b]) {
						covered[a * 16 + b] = true;
						left--;
					}
				}
			}
		}
		return left == 0;
	}

	/** Forgets the rooms this block belongs to or borders on, if the change can matter to them. */
	static void changed(ServerLevel level, BlockPos pos, BlockState from, BlockState to) {
		if (BY_CELL.isEmpty() || shape(from) == shape(to) && HeatSources.kind(from) == HeatSources.kind(to)
				&& !from.is(ModBlocks.COOLER) && !to.is(ModBlocks.COOLER)) {
			return;
		}
		forget(BY_CELL.get(pos.asLong()));
		for (Direction direction : DIRECTIONS) {
			forget(BY_CELL.get(BlockPos.asLong(pos.getX() + direction.getStepX(), pos.getY() + direction.getStepY(), pos.getZ() + direction.getStepZ())));
		}
	}

	private static void forget(Room room) {
		if (room == null) {
			return;
		}
		ROOMS.remove(room);
		LongIterator cells = room.cells.iterator();
		while (cells.hasNext()) {
			long cell = cells.nextLong();
			if (BY_CELL.get(cell) == room) {
				BY_CELL.remove(cell);
			}
		}
	}

	/** Drops rooms nobody asked about for a minute. */
	static void tick(long time) {
		if (time % 200 == 0) {
			for (Room room : List.copyOf(ROOMS)) {
				if (time - room.lastUsed > FORGET_AFTER) {
					forget(room);
				}
			}
		}
	}
}