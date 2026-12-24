package dev.livingseasons.block;

import dev.livingseasons.settings.Settings;
import dev.livingseasons.world.Mud;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Wet ground in spring. Slows walking a little and dries back to what it was. */
public class SoggyGroundBlock extends Block {
	public SoggyGroundBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	public float getSpeedFactor() {
		return (float) (1 - Settings.MUD_SLOWDOWN.get() / 100.0);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		Mud.dry(level, pos, random);
	}
}