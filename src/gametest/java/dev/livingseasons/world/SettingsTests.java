package dev.livingseasons.world;

import dev.livingseasons.net.SettingsPayload;
import dev.livingseasons.season.SeasonState;
import dev.livingseasons.settings.Category;
import dev.livingseasons.settings.Preset;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.SettingValues;
import dev.livingseasons.settings.Settings;
import dev.livingseasons.settings.WorldSettings;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

public class SettingsTests {
	@GameTest
	public void gameRulesAndSettingsNeverDisagree(GameTestHelper test) {
		MinecraftServer server = test.getLevel().getServer();
		WorldSettings.RULES.forEach((rule, setting) -> {
			for (boolean on : new boolean[] {false, true}) {
				WorldSettings.set(server, setting, on ? 1 : 0);
				test.assertValueEqual(server.getGameRules().get(rule), on, "rule after changing " + setting);
			}
			for (boolean on : new boolean[] {false, true}) {
				server.getGameRules().set(rule, on, server);
				test.assertValueEqual(setting.on(), on, "setting after changing the rule for " + setting);
			}
		});
		test.succeed();
	}

	@GameTest
	public void strangersCannotChangeSettings(GameTestHelper test) {
		ServerPlayer player = (ServerPlayer) test.makeMockServerPlayer(GameType.SURVIVAL);
		WorldSettings.receive(player, new SettingsPayload(true, Map.of(Settings.AVALANCHE_DIFFERENCE.id, 99.0)));
		test.assertTrue(Settings.AVALANCHE_DIFFERENCE.get() == 13, "value after a forged packet");
		test.succeed();
	}

	@GameTest
	public void packetsAreForcedIntoRange(GameTestHelper test) {
		SettingValues values = new SettingValues();
		new SettingsPayload(true, Map.of(Settings.SNOW_SPEED.id, Double.POSITIVE_INFINITY, Settings.WIND_STRENGTH.id, Double.NaN,
				Settings.THERMOMETER.id, 0.0, "nonsense", 1.0)).applyTo(values);
		test.assertTrue(values.get(Settings.SNOW_SPEED) == Settings.SNOW_SPEED.max, "infinite value");
		test.assertTrue(values.get(Settings.WIND_STRENGTH) == Settings.WIND_STRENGTH.defaultValue, "not a number");
		test.assertTrue(values.get(Settings.THERMOMETER) == 1, "client settings stay with the client");
		test.succeed();
	}

	@GameTest
	public void resetsRestoreDefaults(GameTestHelper test) {
		MinecraftServer server = test.getLevel().getServer();
		WorldSettings.edit(server, values -> {
			for (Setting setting : Settings.all()) {
				values.set(setting, setting.defaultValue == setting.max ? setting.min : setting.max);
			}
		});
		WorldSettings.reset(server, List.of(Settings.SNOW_SPEED));
		test.assertTrue(Settings.SNOW_SPEED.get() == Settings.SNOW_SPEED.defaultValue, "single reset");
		test.assertTrue(Settings.SNOW_MELT_SPEED.get() != Settings.SNOW_MELT_SPEED.defaultValue, "others untouched");
		WorldSettings.reset(server, Settings.in(Category.SNOW));
		for (Setting setting : Settings.in(Category.SNOW)) {
			test.assertTrue(setting.get() == setting.defaultValue, "category reset of " + setting);
		}
		test.assertTrue(Settings.ICE_SPEED.get() != Settings.ICE_SPEED.defaultValue, "other categories untouched");
		WorldSettings.reset(server, Settings.all());
		test.assertTrue(Settings.ACTIVE.equals(new SettingValues()), "full reset");
		test.succeed();
	}

	@GameTest
	public void presetsLoad(GameTestHelper test) {
		MinecraftServer server = test.getLevel().getServer();
		for (Preset preset : Preset.values()) {
			WorldSettings.edit(server, preset::apply);
		}
		WorldSettings.reset(server, Settings.all());
		test.succeed();
	}

	@GameTest
	public void commands(GameTestHelper test) {
		MinecraftServer server = test.getLevel().getServer();
		var source = server.createCommandSourceStack();
		server.getCommands().performPrefixedCommand(source, "seasons config set avalanches.difference 20");
		test.assertTrue(Settings.AVALANCHE_DIFFERENCE.get() == 20, "config set");
		server.getCommands().performPrefixedCommand(source, "seasons config set avalanches.difference 99999");
		test.assertTrue(Settings.AVALANCHE_DIFFERENCE.get() == 20, "values out of range are refused");
		server.getCommands().performPrefixedCommand(source, "seasons config reset avalanches");
		test.assertTrue(Settings.AVALANCHE_DIFFERENCE.get() == 13, "config reset");
		server.getCommands().performPrefixedCommand(source, "seasons config preset cozy");
		test.assertFalse(Settings.BODY.on(), "preset");
		server.getCommands().performPrefixedCommand(source, "seasons config reset all");
		server.getCommands().performPrefixedCommand(source, "gamerule living_seasons:wildfires false");
		test.assertFalse(Settings.WILDFIRES.on(), "game rule command");
		server.getCommands().performPrefixedCommand(source, "gamerule living_seasons:wildfires true");
		for (String command : new String[] {"seasons", "seasons get", "seasons config get snow.speed", "seasons debug", "seasons debug reset"}) {
			server.getCommands().performPrefixedCommand(source, command);
		}
		test.succeed();
	}

	@GameTest
	public void calendarSurvivesSaving(GameTestHelper test) {
		SeasonState state = SeasonState.get(test.getLevel().getServer());
		var saved = SeasonState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
		SeasonState loaded = SeasonState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
		test.assertValueEqual(loaded.calendar.ticksInSeason(), state.calendar.ticksInSeason(), "ticks");
		test.assertValueEqual(loaded.calendar.season(), state.calendar.season(), "season");
		test.assertValueEqual(loaded.total, state.total, "total");
		test.succeed();
	}
}
