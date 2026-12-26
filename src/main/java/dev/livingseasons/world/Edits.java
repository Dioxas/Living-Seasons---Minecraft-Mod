package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** The only way the mod changes blocks, and the listener that notices when anybody else does. */
public final class Edits {
	/** Clients are told, but neighbours are not updated: seasonal changes must not set off redstone or flowing water. */
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	private static boolean own;

	private Edits() {
	}

	public static boolean set(ServerLevel level, BlockPos pos, BlockState state) {
		boolean before = own;
		own = true;
		SnowCover.changed(pos);
		try {
			return level.setBlock(pos, state, QUIET);
		} finally {
			own = before;
		}
	}

	/** Keeps the snowy side texture of the ground block in step with the snow on it. */
	static void setSnowyBelow(ServerLevel level, BlockPos.MutableBlockPos scratch, BlockPos pos, boolean snowy) {
		scratch.setWithOffset(pos, 0, -1, 0);
		BlockState below = level.getBlockState(scratch);
		if (below.hasProperty(BlockStateProperties.SNOWY) && below.getValue(BlockStateProperties.SNOWY) != snowy) {
			set(level, scratch, below.setValue(BlockStateProperties.SNOWY, snowy));
		}
	}

	/** Called by the chunk for every block change on the server. */
	public static void changed(ServerLevel level, LevelChunk chunk, BlockPos pos, BlockState from, BlockState to) {
		if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
			return;
		}
		Rooms.changed(level, pos, from, to);
		Surroundings.changed(pos, from, to);
		if (own) {
			return;
		}
		if (from.is(BlockTags.BLOCKS_MOTION_IN_HEIGHTMAP) != to.is(BlockTags.BLOCKS_MOTION_IN_HEIGHTMAP) && pos.getY() >= chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX() & 15, pos.getZ() & 15) - 1) {
			WindField.changed(pos);
			Columns.disturbed(pos);
		}
		if (from.isAir() && !to.isAir()) {
			Plants.planted(chunk, pos, to);
		}
		Tracked tracked = chunk.getAttached(Tracked.TYPE);
		if (tracked == null) {
			return;
		}
		if (from.is(Blocks.SNOW)) {
			int layers = to.is(Blocks.SNOW) ? to.getValue(SnowLayerBlock.LAYERS) : 0;
			tracked.put(Tracked.SNOW, pos, Math.min(layers, tracked.get(Tracked.SNOW, pos)));
			Columns.disturbed(pos);
		} else if (ModBlocks.isPile(from)) {
			int layers = ModBlocks.isPile(to) ? to.getValue(LeafPileBlock.LAYERS) : 0;
			tracked.put(Tracked.PILE, pos, Math.min(layers, tracked.get(Tracked.PILE, pos)));
		}
		if (from.is(to.getBlock())) {
			return;
		}
		tracked.put(Tracked.ICE, pos, 0);
		tracked.put(Tracked.WATER, pos, 0);
		tracked.put(Tracked.DRAIN, pos, 0);
		tracked.put(Tracked.PUDDLE, pos, 0);
		if (from.is(Tags.SEASONAL_CROPS)) {
			tracked.put(Tracked.SPRING_CROP, pos, 0);
		}
		tracked.put(Tracked.FLOWER, pos, 0);
		tracked.put(Tracked.BURIED_PILE, pos, 0);
		if (tracked.has(Tracked.SOIL, pos) && !Tags.isSoil(to)) {
			tracked.put(Tracked.SOIL, pos, 0);
		}
		if (!from.is(Blocks.SNOW) || !to.is(Blocks.SNOW)) {
			tracked.takeOriginal(pos);
		}
	}
}