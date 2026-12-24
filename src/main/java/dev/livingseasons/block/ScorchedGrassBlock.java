package dev.livingseasons.block;

import dev.livingseasons.season.Calendar;
import dev.livingseasons.settings.Settings;
import dev.livingseasons.world.Edits;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Burned grass. Slowly turns back into grass; the ground stays fertile for a while. */
public class ScorchedGrassBlock extends Block {
	/** Average time between two random ticks of one block at the vanilla speed. */
	public static final double RANDOM_TICK_INTERVAL = 4096 / 3.0;

	public ScorchedGrassBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (random.nextDouble() < RANDOM_TICK_INTERVAL / (Settings.SCORCH_RECOVERY.get() * Calendar.TICKS_PER_DAY)
				&& level.getMaxLocalRawBrightness(pos.above()) >= 9) {
			Edits.set(level, pos, Blocks.GRASS_BLOCK.defaultBlockState());
		}
	}
}