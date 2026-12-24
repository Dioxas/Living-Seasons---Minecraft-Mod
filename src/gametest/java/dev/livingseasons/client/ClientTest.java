package dev.livingseasons.client;

import dev.livingseasons.client.screen.CalendarScreen;
import dev.livingseasons.client.screen.ScreenHooks;
import dev.livingseasons.client.screen.SettingsScreen;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;

/** Starts the real client, goes through a year and every screen, and takes a picture of each step. */
public final class ClientTest implements FabricClientGameTest {
	private static final String[] TREES = {"oak", "birch", "cherry", "spruce", "dark_oak", "oak", "birch", "acacia"};

	@Override
	public void runTest(ClientGameTestContext context) {
		context.waitForScreen(TitleScreen.class);
		context.waitTicks(40);
		picture(context, "title");
		context.setScreen(() -> ScreenHooks.settings(null));
		context.waitTicks(5);
		picture(context, "settings_new_worlds");
		context.setScreen(TitleScreen::new);
		context.waitForScreen(TitleScreen.class);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			build(server);
			world.getConnection().waitForChunksRender();
			if (wanted("seasons")) {
				seasons(context, server);
			}
			if (wanted("body")) {
				body(context, server);
			}
			if (wanted("screens")) {
				screens(context, server);
			}
		}
	}

	/** -Dliving_seasons.parts=body runs only that part. Without it everything runs. */
	private static boolean wanted(String part) {
		String parts = System.getProperty("living_seasons.parts", "");
		return parts.isEmpty() || parts.contains(part);
	}

	private static void build(TestServerContext server) {
		run(server, "gamemode creative @a", "time set 5000", "tp @a 0 -50 -18 0 20", "fill -34 -60 -16 34 -59 34 minecraft:air");
		for (int i = 0; i < TREES.length; i++) {
			int x = -21 + i % 4 * 14;
			int z = 6 + i / 4 * 13;
			run(server, "place feature minecraft:" + TREES[i] + " " + x + " -60 " + z);
		}
		run(server, "fill -9 -61 -4 9 -61 1 minecraft:water",
				"fill -30 -60 -2 -24 -60 2 minecraft:short_grass", "fill 12 -60 -6 17 -57 -1 minecraft:oak_planks hollow", "fill 11 -56 -7 18 -56 0 minecraft:oak_slab",
				"setblock 14 -59 -6 minecraft:glass", "setblock -12 -60 -6 living_seasons:heater[facing=north]",
				"setblock -13 -60 -6 living_seasons:cooler[facing=north]", "setblock -12 -61 -6 minecraft:redstone_block",
				"setblock -15 -60 -6 living_seasons:scorched_grass", "setblock -16 -60 -6 living_seasons:soggy_ground",
				"setblock -17 -60 -6 living_seasons:leaf_pile_orange[layers=8]", "setblock -18 -60 -6 living_seasons:leaf_pile_red[layers=4]");
	}

	private static void seasons(ClientGameTestContext context, TestServerContext server) {
		run(server, "seasons config set snow.speed 50", "seasons config set snow.melt_speed 50", "seasons config set ice.speed 50", "seasons config set leaves.pile_rate 20",
				"seasons config set performance.column_samples 10");
		for (String stage : new String[] {"mid_spring", "mid_summer", "early_autumn", "mid_autumn", "late_autumn"}) {
			show(context, server, stage, 70);
		}
		run(server, "weather rain");
		show(context, server, "mid_winter", 240);
		run(server, "seasons blizzard");
		context.waitTicks(100);
		picture(context, "season_blizzard");
		run(server, "weather clear");
		context.waitTicks(60);
		picture(context, "season_winter_clear");
		show(context, server, "early_spring", 100);
	}

	private static void show(ClientGameTestContext context, TestServerContext server, String stage, int ticks) {
		run(server, "seasons set " + stage);
		context.waitTicks(ticks);
		check(context.computeOnClient(client -> SeasonView.CLIENT.currentStage().key()).equals(stage), "The client shows the wrong stage");
		picture(context, "season_" + stage);
	}

	private static void body(ClientGameTestContext context, TestServerContext server) {
		run(server, "fill -20 -60 -12 -8 -57 -7 minecraft:air", "tp @a -14 -59 -10 0 25", "give @a living_seasons:straw_hat", "give @a living_seasons:water_flask", "give @a living_seasons:freezing_bag",
				"give @a living_seasons:season_calendar", "give @a living_seasons:cooler", "give @a living_seasons:heater",
				"give @a living_seasons:leaf_pile_orange", "give @a minecraft:snowball");
		context.waitTicks(40);
		picture(context, "blocks");
		run(server, "summon minecraft:armor_stand -12.5 -60 -8 {Rotation:[180f,0f],equipment:{head:{id:\"living_seasons:straw_hat\",count:1}}}",
				"tp @a -12.5 -59.5 -10.5 0 5");
		context.waitTicks(20);
		picture(context, "straw_hat");
		run(server, "gamemode survival @a");
		for (double celsius : new double[] {34.2, 37, 39.6}) {
			run(server, "effect give @a minecraft:instant_health 1 5", "execute as @a run seasons temperature " + celsius);
			context.waitTicks(30);
			picture(context, "body_" + celsius);
		}
		run(server, "execute as @a run seasons temperature 37", "gamemode creative @a");
	}

	private static void screens(ClientGameTestContext context, TestServerContext server) {
		run(server, "seasons config reset all");
		context.waitTicks(5);
		context.setScreen(() -> new PauseScreen(true));
		context.waitTicks(3);
		picture(context, "pause");
		context.clickScreenButton("living_seasons.settings.button");
		context.waitForScreen(SettingsScreen.class);
		context.waitTicks(3);
		picture(context, "settings");
		for (int scale : new int[] {1, 2, 3, 4}) {
			context.runOnClient(client -> {
				client.options.guiScale().set(scale);
				client.resizeGui();
			});
			context.waitTicks(3);
			picture(context, "settings_scale_" + scale);
		}
		context.clickScreenButton("living_seasons.presets.button");
		context.waitTicks(3);
		picture(context, "presets");
		context.setScreen(CalendarScreen::new);
		context.waitTicks(3);
		picture(context, "calendar");
		context.runOnClient(client -> {
			client.options.guiScale().set(2);
			client.resizeGui();
		});
		context.waitTicks(3);
		picture(context, "calendar_scale_2");
		context.setScreen(() -> null);

		// A value changed on the screen reaches the server.
		context.runOnClient(client -> {
			var edited = Settings.ACTIVE.copy();
			edited.set(Settings.ROOF_LAYERS, 31);
			ClientSettings.apply(edited);
		});
		context.waitTicks(20);
		check(server.computeOnServer(s -> Settings.ROOF_LAYERS.whole()) == 31, "The edited setting did not arrive");
		run(server, "seasons config reset all");
	}

	private static void picture(ClientGameTestContext context, String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}

	private static void run(TestServerContext server, String... commands) {
		for (String command : commands) {
			server.runCommand(command);
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}