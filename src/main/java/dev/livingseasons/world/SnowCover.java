package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Stacks vanilla snow layers into columns of any height and takes away only the layers the mod added. */
public final class SnowCover {
	private static final int FULL = 8;
	/** How many blocks snow of one heavy visit may travel to find a lower place. */
	private static final int SPREAD = 12;
	private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos BELOW = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos LOOK = new BlockPos.MutableBlockPos();
	/** Surface heights measured since {@link #startTurn}. Columns this far apart share an entry, so it also says whose it is. */
	private static final int AREA = 64;
	private static final int[] KNOWN = new int[AREA * AREA];
	private static final int[] KNOWN_IN = new int[AREA * AREA];
	private static final long[] KNOWN_OF = new long[AREA * AREA];
	private static int turn = 1;
	static LevelChunk picked;
	static int pickedX;
	static int pickedZ;

	private SnowCover() {
	}

	static int layers(BlockState state) {
		return state.is(Blocks.SNOW) ? state.getValue(SnowLayerBlock.LAYERS) : 0;
	}

	/** Moves the cursor to where the next layer goes and returns the height of the surface in layers. */
	static int surface(LevelChunk chunk, int x, int z, BlockPos.MutableBlockPos cursor) {
		int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1;
		int layers = layers(chunk.getBlockState(cursor.set(x, y, z)));
		while (layers == FULL) {
			layers = layers(chunk.getBlockState(cursor.set(x, ++y, z)));
		}
		return y * FULL + layers;
	}

	/** Forgets all heights. Until the next call only the mod itself changes blocks, and {@link #changed} notices that. */
	static void startTurn() {
		turn++;
	}

	static void changed(BlockPos pos) {
		KNOWN_IN[(pos.getZ() & AREA - 1) * AREA + (pos.getX() & AREA - 1)] = 0;
	}

	/** Like {@link #surface}, but only measures a column again after it changed. */
	static int knownSurface(LevelChunk chunk, int x, int z) {
		int at = (z & AREA - 1) * AREA + (x & AREA - 1);
		long column = (long) x << 32 | z & 0xFFFFFFFFL;
		if (KNOWN_IN[at] != turn || KNOWN_OF[at] != column) {
			KNOWN[at] = surface(chunk, x, z, LOOK);
			KNOWN_IN[at] = turn;
			KNOWN_OF[at] = column;
		}
		return KNOWN[at];
	}

	/** All snow layers on top of a column, no matter who put them there. */
	public static int depth(LevelChunk chunk, int x, int z) {
		int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1;
		return surface(chunk, x, z, AT) - top * FULL;
	}

	/** Layers on top of a column that the mod placed, counted down until the first one that is not ours. */
	static int loose(LevelChunk chunk, int x, int z, int enough) {
		Tracked tracked = chunk.getAttached(Tracked.TYPE);
		if (tracked == null || tracked.count(Tracked.SNOW) == 0) {
			return 0;
		}
		surface(chunk, x, z, AT);
		int layers = layers(chunk.getBlockState(AT));
		if (layers == 0) {
			layers = layers(chunk.getBlockState(AT.move(0, -1, 0)));
		}
		int loose = 0;
		while (layers > 0 && loose < enough) {
			int ours = tracked.get(Tracked.SNOW, AT);
			loose += ours;
			if (ours < layers) {
				break;
			}
			layers = layers(chunk.getBlockState(AT.move(0, -1, 0)));
		}
		return loose;
	}

	/**
	 * Looks at a column and the eight around it that stand on ground of the same height, and picks the one with the
	 * least or the most snow. Snow that lands in the lowest place and leaves from the highest lies evenly on flat
	 * ground. Slopes, steps and walls are never crossed. The result is in {@link #picked}, {@link #pickedX} and
	 * {@link #pickedZ}.
	 *
	 * @param margin how many layers better than the column itself a neighbour has to be
	 * @param amount how many layers move in this visit. More than one would pile up around the column, so the search
	 *            then goes on from neighbour to neighbour.
	 */
	static void pick(ServerLevel level, LevelChunk chunk, int x, int z, boolean highest, int margin, int amount, RandomSource random) {
		int steps = Math.clamp(amount, 1, SPREAD);
		boolean moved = pickBeside(level, chunk, x, z, highest, margin, random);
		while (moved && --steps > 0) {
			moved = pickBeside(level, picked, pickedX, pickedZ, highest, margin, random);
		}
	}

	private static boolean pickBeside(ServerLevel level, LevelChunk chunk, int x, int z, boolean highest, int margin, RandomSource random) {
		picked = chunk;
		pickedX = x;
		pickedZ = z;
		if (!Settings.SNOW_EVEN.on()) {
			return false;
		}
		int ground = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
		int best = knownSurface(chunk, x, z) + (highest ? margin - 1 : 1 - margin);
		// A changing first neighbour keeps the snow from creeping in one direction.
		int first = random.nextInt(8);
		for (int i = 0; i < 8; i++) {
			int cell = first + i & 7;
			cell = cell < 4 ? cell : cell + 1;
			int nextX = x + cell % 3 - 1;
			int nextZ = z + cell / 3 - 1;
			LevelChunk next = nextX >> 4 == chunk.getPos().x() && nextZ >> 4 == chunk.getPos().z() ? chunk
					: level.getChunkSource().getChunkNow(nextX >> 4, nextZ >> 4);
			if (next == null || next.getHeight(Heightmap.Types.MOTION_BLOCKING, nextX & 15, nextZ & 15) != ground) {
				continue;
			}
			int there = knownSurface(next, nextX, nextZ);
			if (highest ? there > best && loose(next, nextX, nextZ, 1) > 0 : there < best && holdsMore(level, next, nextX, nextZ)) {
				best = there;
				picked = next;
				pickedX = nextX;
				pickedZ = nextZ;
			}
		}
		return pickedX != x || pickedZ != z;
	}

	static boolean holdsMore(ServerLevel level, LevelChunk chunk, int x, int z) {
		int surface = knownSurface(chunk, x, z);
		if (Math.floorMod(surface, FULL) != 0) {
			return true;
		}
		return canHold(level, chunk, LOOK.set(x, Math.floorDiv(surface, FULL), z));
	}

	/** True if snow can lie at the cursor, which {@link #surface} has set. */
	static boolean canHold(ServerLevel level, LevelChunk chunk, BlockPos cursor) {
		BlockState there = chunk.getBlockState(cursor);
		if (there.is(Blocks.SNOW)) {
			return true;
		}
		return (there.isAir() || there.is(Tags.SNOW_BURIES) || ModBlocks.isPile(there))
				&& cursor.getY() < level.getMaxY() && Blocks.SNOW.defaultBlockState().canSurvive(level, cursor);
	}

	/**
	 * Adds layers on top of a column.
	 *
	 * @param bury true if entities in the way end up inside the snow instead of on top of it
	 * @return how many layers fit
	 */
	public static int add(ServerLevel level, LevelChunk chunk, int x, int z, int amount, boolean bury) {
		int max = Settings.SNOW_MAX.whole();
		if (max > 0) {
			amount = Math.min(amount, max - depth(chunk, x, z));
		}
		int added = 0;
		Tracked tracked = Tracked.of(chunk);
		while (added < amount) {
			surface(chunk, x, z, AT);
			if (!canHold(level, chunk, AT)) {
				break;
			}
			BlockState there = chunk.getBlockState(AT);
			int layers = layers(there);
			if (ModBlocks.isPile(there)) {
				if (!Settings.PILE_SNOW.on()) {
					break;
				}
				added += bury(level, tracked, there);
				continue;
			}
			if (layers == 0 && !there.isAir()) {
				tracked.setOriginal(AT, there);
			}
			int step = Math.min(amount - added, FULL - layers);
			BlockState snow = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers + step);
			if (!bury) {
				Block.pushEntitiesUp(there, snow, level, AT);
			}
			Edits.set(level, AT, snow);
			tracked.put(Tracked.SNOW, AT, tracked.get(Tracked.SNOW, AT) + step);
			if (layers == 0) {
				Edits.setSnowyBelow(level, BELOW, AT, true);
			}
			added += step;
		}
		if (added > 0) {
			chunk.markUnsaved();
		}
		return added;
	}

	/** Snow covers a leaf pile: one leaf layer is crushed, the rest waits underneath until the thaw. */
	private static int bury(ServerLevel level, Tracked tracked, BlockState pile) {
		int leaves = pile.getValue(LeafPileBlock.LAYERS);
		int ours = tracked.get(Tracked.PILE, AT);
		tracked.put(Tracked.PILE, AT, 0);
		// Something that stood here before the leaves is worth more than the leaves.
		BlockState before = tracked.original(AT);
		boolean keepLeaves = leaves > 1 && (before == null || ModBlocks.isPile(before));
		if (keepLeaves) {
			tracked.setOriginal(AT, pile.setValue(LeafPileBlock.LAYERS, leaves - 1));
		}
		int snow = Math.clamp(leaves / 2, 1, FULL);
		Edits.set(level, AT, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, snow));
		tracked.put(Tracked.SNOW, AT, snow);
		if (keepLeaves && ours > 0) {
			tracked.put(Tracked.BURIED_PILE, AT, Math.min(ours, leaves - 1));
		}
		Edits.setSnowyBelow(level, BELOW, AT, true);
		return 1;
	}

	/** Takes up to this many of our layers off the top and returns how many there were. */
	public static int remove(ServerLevel level, LevelChunk chunk, int x, int z, int amount) {
		Tracked tracked = chunk.getAttached(Tracked.TYPE);
		if (tracked == null || tracked.count(Tracked.SNOW) == 0) {
			return 0;
		}
		int removed = 0;
		while (removed < amount) {
			surface(chunk, x, z, AT);
			int layers = layers(chunk.getBlockState(AT));
			if (layers == 0) {
				layers = layers(chunk.getBlockState(AT.move(0, -1, 0)));
			}
			int step = Math.min(amount - removed, Math.min(layers, tracked.get(Tracked.SNOW, AT)));
			if (step <= 0) {
				break;
			}
			tracked.put(Tracked.SNOW, AT, tracked.get(Tracked.SNOW, AT) - step);
			if (step < layers) {
				Edits.set(level, AT, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers - step));
			} else {
				uncover(level, tracked);
			}
			removed += step;
		}
		if (removed > 0) {
			chunk.markUnsaved();
		}
		return removed;
	}

	/**
	 * Takes our layers off the ground below a tree that has its leaves back, where {@link #remove} only sees the leaves.
	 *
	 * @param y the first block above the ground
	 */
	static int removeBelow(ServerLevel level, LevelChunk chunk, int x, int y, int z, int amount) {
		Tracked tracked = chunk.getAttached(Tracked.TYPE);
		if (tracked == null || tracked.count(Tracked.SNOW) == 0) {
			return 0;
		}
		AT.set(x, y, z);
		while (layers(chunk.getBlockState(AT)) > 0) {
			AT.move(0, 1, 0);
		}
		int removed = 0;
		while (removed < amount) {
			int layers = layers(chunk.getBlockState(AT.move(0, -1, 0)));
			int ours = Math.min(layers, tracked.get(Tracked.SNOW, AT));
			int step = Math.min(amount - removed, ours);
			if (step <= 0) {
				break;
			}
			tracked.put(Tracked.SNOW, AT, ours - step);
			removed += step;
			if (step < layers) {
				Edits.set(level, AT, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers - step));
				break;
			}
			uncover(level, tracked);
		}
		if (removed > 0) {
			chunk.markUnsaved();
		}
		return removed;
	}

	private static void uncover(ServerLevel level, Tracked tracked) {
		BlockState original = tracked.takeOriginal(AT);
		boolean returns = original != null && original.canSurvive(level, AT);
		Edits.set(level, AT, returns ? original : Blocks.AIR.defaultBlockState());
		if (returns && ModBlocks.isPile(original)) {
			tracked.put(Tracked.PILE, AT, tracked.get(Tracked.BURIED_PILE, AT));
		}
		tracked.put(Tracked.BURIED_PILE, AT, 0);
		Edits.setSnowyBelow(level, BELOW, AT, false);
	}
}
