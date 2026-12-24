package dev.livingseasons.block;

import dev.livingseasons.item.FreezingBagItem;
import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Cooler and heater. LIT means running, which needs an unbroken redstone signal. */
public class MachineBlock extends BaseEntityBlock {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public final boolean cooler;

	public MachineBlock(boolean cooler, BlockBehaviour.Properties properties) {
		super(properties);
		this.cooler = cooler;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
	}

	public boolean isEnabled() {
		return (cooler ? Settings.COOLER : Settings.HEATER).on();
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new MachineBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.MACHINE, MachineBlockEntity::tick);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (!cooler || !(stack.getItem() instanceof FreezingBagItem) || !state.getValue(LIT)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
			return machine.insert(stack, player) ? InteractionResult.SUCCESS_SERVER : InteractionResult.CONSUME;
		}
		return InteractionResult.CONSUME;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!cooler) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof MachineBlockEntity machine && machine.remove(player)) {
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LIT) || random.nextInt(3) != 0) {
			return;
		}
		Direction facing = state.getValue(FACING);
		double side = random.nextDouble() * 0.6 - 0.3;
		double x = pos.getX() + 0.5 + facing.getStepX() * 0.55 + facing.getStepZ() * side;
		double z = pos.getZ() + 0.5 + facing.getStepZ() * 0.55 + facing.getStepX() * side;
		level.addParticle(cooler ? ParticleTypes.SNOWFLAKE : ParticleTypes.SMOKE, x, pos.getY() + 0.35 + random.nextDouble() * 0.3, z,
				facing.getStepX() * 0.03, cooler ? -0.01 : 0.01, facing.getStepZ() * 0.03);
	}
}