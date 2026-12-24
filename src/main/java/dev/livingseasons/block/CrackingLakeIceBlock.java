package dev.livingseasons.block;

import dev.livingseasons.world.IceBreaking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Thin ice and lake ice: the first two stages of a freezing lake. Not related to vanilla's brittle ice. */
public class CrackingLakeIceBlock extends IceBlock {
	public static final IntegerProperty CRACKS = IntegerProperty.create("cracks", 0, 3);
	public final boolean thin;

	public CrackingLakeIceBlock(boolean thin, BlockBehaviour.Properties properties) {
		super(properties);
		this.thin = thin;
		registerDefaultState(stateDefinition.any().setValue(CRACKS, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CRACKS);
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		if (level instanceof ServerLevel server && state.getValue(CRACKS) == 0) {
			IceBreaking.stepped(server, pos, state, this, entity);
		}
		super.stepOn(level, pos, state, entity);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		IceBreaking.advance(level, pos, state);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		// Vanilla ice melts next to light here; lake ice only follows the season.
	}

	@Override
	protected boolean skipRendering(BlockState state, BlockState neighbour, Direction direction) {
		return neighbour.is(this) || super.skipRendering(state, neighbour, direction);
	}
}