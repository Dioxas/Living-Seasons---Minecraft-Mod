package dev.livingseasons.world;

import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Fallen leaves, up to 16 layers of one pixel. The block only stores its height; the client draws the slopes. */
public class LeafPileBlock extends Block {
	public static final int MAX_LAYERS = 16;
	public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 1, MAX_LAYERS);
	private static final VoxelShape[] SHAPES = Block.boxes(MAX_LAYERS, layers -> Block.column(16, 0, Math.max(1, layers)));
	/** Below this height leaves only cover the feet and do not slow anybody down. */
	private static final int DEEP = 4;

	public LeafPileBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LAYERS, 1));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LAYERS);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES[state.getValue(LAYERS)];
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
		return SHAPES[state.getValue(LAYERS)];
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return true;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
		if (!(entity instanceof LivingEntity)) {
			return;
		}
		int layers = state.getValue(LAYERS);
		if (layers >= DEEP && entity.getInBlockState().is(this)) {
			double slow = 1 - Settings.PILE_SLOWDOWN.get() / 100.0 * layers / MAX_LAYERS;
			if (slow < 1 || Settings.PILE_SINK.on()) {
				entity.makeStuckInBlock(state, new Vec3(slow, Settings.PILE_SINK.on() ? 1.5 : 1, slow));
			}
		}
		if (level instanceof ServerLevel server) {
			Piles.walked(server, pos, state, entity);
		}
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		BlockPos below = pos.below();
		BlockState ground = level.getBlockState(below);
		return ground.isFaceSturdy(level, below, Direction.UP) || ground.getBlock() instanceof LeafPileBlock && ground.getValue(LAYERS) == MAX_LAYERS;
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
		return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
				: super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
		if (context.getItemInHand().is(asItem()) && state.getValue(LAYERS) < MAX_LAYERS) {
			return !context.replacingClickedOnBlock() || context.getClickedFace() == Direction.UP;
		}
		return !context.getItemInHand().is(asItem()) && state.getValue(LAYERS) <= DEEP;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState there = context.getLevel().getBlockState(context.getClickedPos());
		return there.is(this) ? there.setValue(LAYERS, Math.min(MAX_LAYERS, there.getValue(LAYERS) + 1)) : defaultBlockState();
	}
}