package dev.livingseasons.item;

import dev.livingseasons.registry.ModItems;
import dev.livingseasons.season.Calendar;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Keeps its holder cool until it thaws. The item stores the calendar time at which that happens; a bag without a time
 * is fresh and starts to thaw as soon as somebody carries it.
 */
public class FreezingBagItem extends Item {
	private static final int BAR_STEPS = 13;
	private static final int BAR_COLOUR = 0x6FB7E0;

	public FreezingBagItem(Item.Properties properties) {
		super(properties);
	}

	private static long duration() {
		return Math.max(1, Math.round(Settings.BAG_DAYS.get() * Calendar.TICKS_PER_DAY));
	}

	public static boolean isFresh(ItemStack stack) {
		return !stack.has(ModItems.THAWS_AT);
	}

	public static boolean isFrozen(ItemStack stack, long total) {
		Long until = stack.get(ModItems.THAWS_AT);
		return until == null || until > total;
	}

	/** For the server, which always knows the time. */
	public static boolean isFrozen(ItemStack stack) {
		return isFrozen(stack, SeasonView.SERVER.total);
	}

	public static void freeze(ItemStack stack) {
		stack.remove(ModItems.THAWS_AT);
	}

	public static void thaw(ItemStack stack) {
		stack.set(ModItems.THAWS_AT, 0L);
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
		if (isFresh(stack)) {
			stack.set(ModItems.THAWS_AT, SeasonView.SERVER.total + duration());
		}
	}

	/** Share of the cooling time that is left, seen from the client. */
	private static double left(ItemStack stack) {
		Long until = stack.get(ModItems.THAWS_AT);
		return until == null ? 1 : Math.clamp((until - SeasonView.CLIENT.total) / (double) duration(), 0.0, 1.0);
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		double left = left(stack);
		return left > 0 && left < 1;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.max(1, (int) Math.round(BAR_STEPS * left(stack)));
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return BAR_COLOUR;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		double left = left(stack);
		lines.accept((left > 0 ? Component.translatable("item.living_seasons.freezing_bag.frozen", Math.round(left * 100))
				: Component.translatable("item.living_seasons.freezing_bag.thawed")).withStyle(ChatFormatting.GRAY));
	}
}
