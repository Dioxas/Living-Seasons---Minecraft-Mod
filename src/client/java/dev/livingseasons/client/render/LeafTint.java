package dev.livingseasons.client.render;

import java.util.List;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.season.Foliage;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The seasonal colour of leaves that vanilla tints. Going through the normal tint also colours the particles of a broken
 * block and vanilla's own falling leaves.
 */
public record LeafTint(BlockTintSource base) implements BlockTintSource {
	private static final int YOUNG = 0xA6E05A;
	private static final int BIRCH = 0xFF80A755;
	private static final int SPRUCE = 0xFF619961;

	public static void register() {
		BlockTintSource foliage = new LeafTint(BlockTintSources.foliage());
		for (Block leaves : List.of(Blocks.OAK_LEAVES, Blocks.JUNGLE_LEAVES, Blocks.ACACIA_LEAVES, Blocks.DARK_OAK_LEAVES, Blocks.MANGROVE_LEAVES)) {
			BlockColorRegistry.register(List.of(foliage), leaves);
		}
		BlockColorRegistry.register(List.of(new LeafTint(BlockTintSources.constant(BIRCH))), Blocks.BIRCH_LEAVES);
		BlockColorRegistry.register(List.of(new LeafTint(BlockTintSources.constant(SPRUCE))), Blocks.SPRUCE_LEAVES);
		BlockColorRegistry.register(List.of(BlockTintSources.water()), ModBlocks.PUDDLE);
	}

	@Override
	public int color(BlockState state) {
		return base.color(state);
	}

	@Override
	public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
		return seasonal(base.colorInWorld(state, level, pos), state, pos);
	}

	@Override
	public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
		return seasonal(base.colorAsTerrainParticle(state, level, pos), state, pos);
	}

	/** The colour of one block of leaves today, given its everyday green. */
	public static int seasonal(int green, BlockState state, BlockPos pos) {
		if (!LeafState.active || LeafModel.isEvergreen(state)) {
			return green;
		}
		double altitude = Foliage.altitude(pos.getY(), LeafState.seaLevel);
		double turned = LeafModel.turned(LeafState.stages, altitude, Foliage.random(pos.getX(), pos.getY(), pos.getZ()));
		int now = Colours.mix(Foliage.youth(LeafState.stages, altitude) * 0.6, green, YOUNG);
		return Colours.mix(turned, now, LeafModel.autumnColour(state));
	}
}