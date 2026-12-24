package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Stacks vanilla snow layers into columns of any height and takes away only the layers the mod added. */
public final class SnowCover {
	private static final int FULL = 8;
	private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos BELOW = new BlockPos.MutableBlockPos();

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
