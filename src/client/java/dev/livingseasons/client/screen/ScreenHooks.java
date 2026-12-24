package dev.livingseasons.client.screen;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import dev.livingseasons.LivingSeasons;
import dev.livingseasons.item.SeasonCalendarItem;
import dev.livingseasons.settings.Settings;
import dev.livingseasons.settings.SettingValues;
import dev.livingseasons.settings.SettingsFile;
import dev.livingseasons.settings.WorldSettings;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** All the ways into the mod's screens. */
public final class ScreenHooks {
	private static final Identifier ICON = LivingSeasons.id("icon/seasons");
	private static final Component NAME = Component.translatable("living_seasons.settings.button");

	/** What the player has chosen for the world on the creation screen. */
	private static SettingValues chosen = new SettingValues();
	private static WorldCreationUiState chosenFor;

	private ScreenHooks() {
	}

	public static void register() {
		SeasonCalendarItem.openScreen = () -> Minecraft.getInstance().gui.setScreen(new CalendarScreen());
		KeyMapping.Category category = KeyMapping.Category.register(LivingSeasons.id("main"));
		KeyMapping settings = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.living_seasons.settings", InputConstants.KEY_O, category));
		KeyMapping calendar = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.living_seasons.calendar", InputConstants.KEY_K, category));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (settings.consumeClick()) {
				client.gui.setScreen(settings(null));
			}
			while (calendar.consumeClick()) {
				client.gui.setScreen(new CalendarScreen());
			}
		});
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof TitleScreen) {
				// Right of the button for single player, where vanilla leaves room.
				Screens.getWidgets(screen).add(icon(screen, width / 2 + 104, height / 4 + 48));
			} else if (screen instanceof PauseScreen pause && pause.showsPauseMenu()) {
				addToPauseMenu(screen, height);
			}
		});
	}

	/** The settings of the world the player is in, or the defaults for new ones outside a world. */
	public static Screen settings(Screen parent) {
		return new SettingsScreen(parent, Minecraft.getInstance().level != null ? SettingsTarget.world() : SettingsTarget.newWorlds());
	}

	private static AbstractWidget icon(Screen screen, int x, int y) {
		SpriteIconButton button = SpriteIconButton.builder(NAME, b -> Minecraft.getInstance().gui.setScreen(settings(screen)), true).width(20)
				.sprite(ICON, 16, 16).withTootip().build();
		button.setPosition(x, y);
		return button;
	}

	private static void addToPauseMenu(Screen screen, int height) {
		List<AbstractWidget> widgets = Screens.getWidgets(screen);
		int bottom = 0;
		for (AbstractWidget widget : widgets) {
			bottom = Math.max(bottom, widget.getBottom());
		}
		if (bottom + 24 <= height) {
			widgets.add(Button.builder(NAME, b -> Minecraft.getInstance().gui.setScreen(settings(screen))).bounds(screen.width / 2 - 102, bottom + 4, 204, 20)
					.build());
		} else {
			widgets.add(icon(screen, screen.width / 2 + 106, bottom - 20));
		}
	}

	/** Two widgets for the world creation screen: every setting, and a direct switch for wildfires. */
	public static List<AbstractWidget> forNewWorld(CreateWorldScreen screen) {
		begin(screen);
		WorldCreationUiState state = screen.getUiState();
		Button all = Button.builder(NAME, b -> Minecraft.getInstance().gui.setScreen(new SettingsScreen(screen, SettingsTarget.creating(chosen,
				() -> toRules(state))))).width(210).build();
		CycleButton<Boolean> wildfires = CycleButton.onOffBuilder(chosen.get(Settings.WILDFIRES) != 0).create(0, 0, 210, 20,
				Component.translatable(Settings.WILDFIRES.nameKey()), (button, on) -> {
					chosen.set(Settings.WILDFIRES, on ? 1 : 0);
					toRules(state);
				});
		wildfires.setTooltip(Tooltip.create(Component.translatable(Settings.WILDFIRES.descriptionKey())));
		state.addListener(changed -> {
			// The rule may have been changed in the list of game rules.
			fromRules(state);
			wildfires.setValue(chosen.get(Settings.WILDFIRES) != 0);
		});
		return List.of(wildfires, all);
	}

	private static void begin(CreateWorldScreen screen) {
		WorldCreationUiState state = screen.getUiState();
		if (chosenFor == state) {
			return;
		}
		chosenFor = state;
		chosen = SettingsFile.read(WorldSettings.newWorldDefaults()).values();
		// A world that is being created again brings its old rules along; they win over the defaults.
		WorldSettings.RULES.forEach((rule, setting) -> {
			boolean on = state.getGameRules().get(rule);
			if (on != (setting.defaultValue != 0)) {
				chosen.set(setting, on ? 1 : 0);
			}
		});
		toRules(state);
	}

	private static void toRules(WorldCreationUiState state) {
		WorldSettings.RULES.forEach((rule, setting) -> state.getGameRules().set(rule, chosen.get(setting) != 0, null));
	}

	private static void fromRules(WorldCreationUiState state) {
		WorldSettings.RULES.forEach((rule, setting) -> chosen.set(setting, state.getGameRules().get(rule) ? 1 : 0));
	}

	/** The world is about to be created with these settings. */
	public static void create(CreateWorldScreen screen) {
		begin(screen);
		fromRules(screen.getUiState());
		WorldSettings.setPending(chosen.copy());
	}
}