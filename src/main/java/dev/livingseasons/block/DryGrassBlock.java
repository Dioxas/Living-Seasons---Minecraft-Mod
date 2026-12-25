package dev.livingseasons.block;

import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Grass without water. Where it appears and when it turns green again is decided by the season, not by the block. */
public class DryGrassBlock extends SnowyBlock {
	public DryGrassBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}
}