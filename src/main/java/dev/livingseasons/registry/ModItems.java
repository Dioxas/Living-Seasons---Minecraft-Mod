package dev.livingseasons.registry;

import com.mojang.serialization.Codec;
import dev.livingseasons.LivingSeasons;
import dev.livingseasons.item.FreezingBagItem;
import dev.livingseasons.item.SeasonCalendarItem;
import dev.livingseasons.item.WaterFlaskItem;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.Settings;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

public final class ModItems {
	/** Calendar time at which a freezing bag thaws. Missing on a bag that is still fresh. */
	public static final DataComponentType<Long> THAWS_AT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, LivingSeasons.id("thaws_at"),
			DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());
	/** Sips left in a water flask. Missing on an empty one. */
	public static final DataComponentType<Integer> SIPS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, LivingSeasons.id("sips"),
			DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

	/** Items that warm like a torch while held. */
	public static final TagKey<Item> HELD_HEAT_SOURCES = TagKey.create(Registries.ITEM, LivingSeasons.id("held_heat_sources"));

	public static final Item LEAF_PILE_ORANGE = pile(ModBlocks.LEAF_PILE_ORANGE);
	public static final Item LEAF_PILE_RED = pile(ModBlocks.LEAF_PILE_RED);
	public static final Item LEAF_PILE_YELLOW = pile(ModBlocks.LEAF_PILE_YELLOW);
	public static final Item LEAF_PILE_BROWN = pile(ModBlocks.LEAF_PILE_BROWN);
	public static final Item DRY_GRASS = block(ModBlocks.DRY_GRASS, new Item.Properties());
	public static final Item COOLER = block(ModBlocks.COOLER, new Item.Properties());
	public static final Item HEATER = block(ModBlocks.HEATER, new Item.Properties());
	public static final Item FREEZING_BAG = register("freezing_bag", FreezingBagItem::new, new Item.Properties().stacksTo(1));
	public static final Item STRAW_HAT = register("straw_hat", Item::new, new Item.Properties().stacksTo(1)
			.component(net.minecraft.core.component.DataComponents.EQUIPPABLE,
					Equippable.builder(EquipmentSlot.HEAD).setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER).build()));
	public static final Item WATER_FLASK = register("water_flask", WaterFlaskItem::new, new Item.Properties().stacksTo(1));
	public static final Item SEASON_CALENDAR = register("season_calendar", SeasonCalendarItem::new, new Item.Properties().stacksTo(1));

	/** The switch that stops each item from being crafted and from having an effect. */
	public static final Map<Item, Setting> SWITCHES = Map.of(COOLER, Settings.COOLER, HEATER, Settings.HEATER, FREEZING_BAG, Settings.FREEZING_BAG,
			STRAW_HAT, Settings.STRAW_HAT, WATER_FLASK, Settings.WATER_FLASK, SEASON_CALENDAR, Settings.CALENDAR_ITEM);

	private static final List<Item> TAB_ORDER = List.of(COOLER, HEATER, FREEZING_BAG, STRAW_HAT, WATER_FLASK, SEASON_CALENDAR, LEAF_PILE_ORANGE,
			LEAF_PILE_RED, LEAF_PILE_YELLOW, LEAF_PILE_BROWN, DRY_GRASS);

	private ModItems() {
	}

	private static Item pile(Block block) {
		return block(block, new Item.Properties().compostable(ContextIntProviders.COMPOSTABLE_LOW));
	}

	private static Item block(Block block, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BuiltInRegistries.BLOCK.getKey(block));
		return Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(block, properties.setId(key).useBlockDescriptionPrefix()));
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, LivingSeasons.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void register() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, LivingSeasons.id("living_seasons"),
				FabricCreativeModeTab.builder().title(Component.translatable("itemGroup.living_seasons")).icon(() -> new ItemStack(SEASON_CALENDAR))
						.displayItems((parameters, output) -> {
							TAB_ORDER.forEach(output::accept);
							ItemStack full = new ItemStack(WATER_FLASK);
							WaterFlaskItem.setSips(full, Settings.FLASK_SIPS.whole());
							output.accept(full);
						}).build());
	}

	/** True if the player switched this item off, so no recipe may produce it. */
	public static boolean isDisabled(ItemStack stack) {
		Setting setting = SWITCHES.get(stack.getItem());
		return setting != null && !setting.on();
	}
}
