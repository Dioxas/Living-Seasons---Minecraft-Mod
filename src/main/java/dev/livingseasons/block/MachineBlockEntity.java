package dev.livingseasons.block;

import dev.livingseasons.item.FreezingBagItem;
import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Counts how long the signal has lasted, and holds a freezing bag while a cooler freezes it. */
public class MachineBlockEntity extends BlockEntity {
	private static final int TICKS_PER_SECOND = 20;

	private int powered;
	private int freezing;
	private ItemStack bag = ItemStack.EMPTY;

	public MachineBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.MACHINE, pos, state);
	}

	static void tick(Level level, BlockPos pos, BlockState state, MachineBlockEntity machine) {
		MachineBlock block = (MachineBlock) state.getBlock();
		boolean running = state.getValue(MachineBlock.LIT);
		boolean signal = !Settings.MACHINE_REDSTONE.on() || level.hasNeighborSignal(pos);
		machine.powered = signal && block.isEnabled() ? machine.powered + 1 : 0;
		boolean wanted = machine.powered > 0 && (running || !Settings.MACHINE_REDSTONE.on()
				|| machine.powered >= Settings.MACHINE_DELAY.get() * TICKS_PER_SECOND);
		if (wanted != running) {
			level.setBlockAndUpdate(pos, state.setValue(MachineBlock.LIT, wanted));
			level.playSound(null, pos, wanted ? SoundEvents.COPPER_BULB_TURN_ON : SoundEvents.COPPER_BULB_TURN_OFF, SoundSource.BLOCKS, 1, 0.8F);
		}
		if (wanted && !machine.bag.isEmpty() && !FreezingBagItem.isFrozen(machine.bag)) {
			machine.freezing++;
			if (machine.freezing >= Settings.BAG_REFREEZE.whole() * TICKS_PER_SECOND) {
				machine.freezing = 0;
				FreezingBagItem.freeze(machine.bag);
				level.playSound(null, pos, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.BLOCKS, 0.6F, 1.5F);
			}
			machine.setChanged();
		}
	}

	boolean insert(ItemStack stack, Player player) {
		if (!bag.isEmpty() || FreezingBagItem.isFresh(stack)) {
			return false;
		}
		bag = stack.consumeAndReturn(1, player);
		FreezingBagItem.thaw(bag);
		freezing = 0;
		setChanged();
		level.playSound(null, getBlockPos(), SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1, 0.8F);
		return true;
	}

	boolean remove(Player player) {
		if (bag.isEmpty()) {
			return false;
		}
		if (!FreezingBagItem.isFrozen(bag)) {
			int left = Settings.BAG_REFREEZE.whole() - freezing / TICKS_PER_SECOND;
			player.sendOverlayMessage(Component.translatable("living_seasons.cooler.freezing", left));
			if (!player.isShiftKeyDown()) {
				return true;
			}
		}
		ItemStack taken = bag;
		bag = ItemStack.EMPTY;
		freezing = 0;
		setChanged();
		if (!player.addItem(taken)) {
			player.drop(taken, false, Prediction.SERVER_ONLY);
		}
		level.playSound(null, getBlockPos(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1, 0.8F);
		return true;
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		powered = input.getIntOr("powered", 0);
		freezing = input.getIntOr("freezing", 0);
		bag = input.read("bag", ItemStack.CODEC).orElse(ItemStack.EMPTY);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("powered", powered);
		output.putInt("freezing", freezing);
		if (!bag.isEmpty()) {
			output.store("bag", ItemStack.CODEC, bag);
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null && !bag.isEmpty()) {
			Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), bag);
		}
	}
}