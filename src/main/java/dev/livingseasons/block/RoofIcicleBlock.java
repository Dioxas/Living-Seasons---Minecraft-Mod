package dev.livingseasons.block;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** An icicle under a roof edge. Part 0 is the tip, 1 the middle, 2 the base of a full-length icicle. */
public class RoofIcicleBlock extends Block implements Fallable {
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);
	private static final VoxelShape[] SHAPES = {Block.column(6, 5, 16), Block.column(8, 0, 16), Block.column(10, 0, 16)};

	public RoofIcicleBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(PART, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PART);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES[state.getValue(PART)];
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		BlockPos above = pos.above();
		BlockState holder = level.getBlockState(above);
		return holder.is(this) && holder.getValue(PART) > state.getValue(PART) || holder.isFaceSturdy(level, above, Direction.DOWN);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
		if (direction == Direction.UP && !canSurvive(state, level, pos)) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	/** Lets the whole icicle that starts at this block fall. */
	public static void drop(ServerLevel level, BlockPos top, float damagePerBlock) {
		BlockPos.MutableBlockPos pos = top.mutable();
		BlockState state = level.getBlockState(pos);
		while (state.is(ModBlocks.ROOF_ICICLE)) {
			FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, state);
			falling.dropItem = false;
			if (damagePerBlock > 0) {
				falling.setHurtsEntities(damagePerBlock, Settings.ICICLE_MAX_DAMAGE.whole());
			}
			state = level.getBlockState(pos.move(Direction.DOWN));
		}
	}

	@Override
	public void onLand(Level level, BlockPos pos, BlockState state, BlockState replaced, FallingBlockEntity entity) {
		level.destroyBlock(pos, false);
	}

	@Override
	public DamageSource getFallDamageSource(Entity entity) {
		return entity.damageSources().fallingStalactite(entity);
	}
}