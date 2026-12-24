package dev.livingseasons.item;

import dev.livingseasons.settings.Settings;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Opens the calendar screen. */
public class SeasonCalendarItem extends Item {
	/** Set by the client, so that this class never touches client code. */
	public static Runnable openScreen = () -> { };

	public SeasonCalendarItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!Settings.CALENDAR_ITEM.on()) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			openScreen.run();
		}
		return InteractionResult.SUCCESS;
	}
}
