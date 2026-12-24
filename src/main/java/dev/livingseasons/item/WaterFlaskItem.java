package dev.livingseasons.item;

import dev.livingseasons.body.Body;
import dev.livingseasons.registry.ModItems;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Holds a few sips of water that cool the drinker. Refills at any water. */
public class WaterFlaskItem extends Item {
	private static final int DRINK_TICKS = 24;
	private static final int BAR_STEPS = 13;
	private static final int BAR_COLOUR = 0x3F76E4;

	public WaterFlaskItem(Item.Properties properties) {
		super(properties);
	}

	public static int sips(ItemStack stack) {
		return stack.getOrDefault(ModItems.SIPS, 0);
	}

	/** An empty flask has no component at all, which the item model uses to pick the texture. */
	public static void setSips(ItemStack stack, int sips) {
		if (sips > 0) {
			stack.set(ModItems.SIPS, sips);
		} else {
			stack.remove(ModItems.SIPS);
		}
	}

	private static void fill(ItemStack stack, Level level, Player player) {
		setSips(stack, Settings.FLASK_SIPS.whole());
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1, 0.9F);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!Settings.WATER_FLASK.on()) {
			return InteractionResult.PASS;
		}
		ItemStack stack = player.getItemInHand(hand);
		if (sips(stack) < Settings.FLASK_SIPS.whole()) {
			BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
			if (hit.getType() == HitResult.Type.BLOCK && level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)
					&& level.mayInteract(player, hit.getBlockPos())) {
				fill(stack, level, player);
				return InteractionResult.SUCCESS;
			}
		}
		return sips(stack) > 0 ? ItemUtils.startUsingInstantly(level, player, hand) : InteractionResult.PASS;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);
		Player player = context.getPlayer();
		if (!Settings.WATER_FLASK.on() || player == null || !state.is(Blocks.WATER_CAULDRON) || sips(context.getItemInHand()) >= Settings.FLASK_SIPS.whole()) {
			return InteractionResult.PASS;
		}
		fill(context.getItemInHand(), level, player);
		if (!level.isClientSide()) {
			LayeredCauldronBlock.lowerFillLevel(state, level, pos);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		int sips = sips(stack);
		if (sips > 0) {
			if (!(entity instanceof Player player) || !player.isCreative()) {
				setSips(stack, sips - 1);
			}
			if (entity instanceof ServerPlayer player) {
				Body.cool(player, Settings.FLASK_COOLING.get());
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.5F, 1);
			}
		}
		return stack;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return DRINK_TICKS;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.DRINK;
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		int sips = sips(stack);
		return sips > 0 && sips < Settings.FLASK_SIPS.whole();
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.clamp(Math.round(BAR_STEPS * sips(stack) / (float) Settings.FLASK_SIPS.whole()), 1, BAR_STEPS);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return BAR_COLOUR;
	}
}
