package dev.livingseasons.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.livingseasons.client.screen.CalendarScreen;
import dev.livingseasons.client.screen.ScreenHooks;
import dev.livingseasons.client.screen.SettingsScreen;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import dev.livingseasons.world.Avalanches;
import dev.livingseasons.world.CatchUp;
import dev.livingseasons.world.Tracked;
import dev.livingseasons.world.Turns;
import dev.livingseasons.world.Work;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

/** Starts the real client, goes through a year and every screen, and takes a picture of each step. */
public final class ClientTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("living_seasons_measure");
	private static final String[] TREES = {"oak", "birch", "cherry", "spruce", "dark_oak", "oak", "birch", "acacia"};

	@Override
	public void runTest(ClientGameTestContext context) {
		context.waitForScreen(TitleScreen.class);
		context.waitTicks(40);
		picture(context, "title");
		context.setScreen(() -> ScreenHooks.settings(null));
		context.waitTicks(5);
		picture(context, "settings_new_worlds");
		context.runOnClient(client -> CreateWorldScreen.openFresh(client, () -> client.gui.setScreen(new TitleScreen())));
		context.waitForScreen(CreateWorldScreen.class);
		context.runOnClient(client -> client.gui.screen().keyPressed(new KeyEvent(InputConstants.KEY_3, 0, InputConstants.MOD_CONTROL, false)));
		context.waitTicks(5);
		picture(context, "create_world");
		context.setScreen(TitleScreen::new);
		context.waitForScreen(TitleScreen.class);
		if (wanted("play")) {
			play(context);
		}
		if (wanted("nature")) {
			nature(context);
		}
		TestWorldSave save;
		int[] before = new int[4];
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			save = world.getWorldSave();
			TestServerContext server = world.getServer();
			build(server);
			world.getConnection().waitForChunksRender();
			if (wanted("seasons")) {
				seasons(context, server);
			}
			if (wanted("avalanche")) {
				avalanche(context, server);
			}
			if (wanted("piles")) {
				piles(context, server);
			}
			if (wanted("body")) {
				body(context, server);
			}
			if (wanted("screens")) {
				screens(context, server);
			}
			run(server, "seasons config set roofs.layers 33", "seasons set mid_winter 6");
			settle(context, server);
			record(server, before);
		}
		int[] after = new int[4];
		try (TestSingleplayerContext world = save.open()) {
			record(world.getServer(), after);
			run(world.getServer(), "seasons config reset all");
		}
		check(before[0] > 1000, "There was no snow to save");
		check(Math.abs(before[0] - after[0]) < before[0] / 20, "Snow of the mod was forgotten: " + before[0] + " before, " + after[0] + " after");
		check(before[1] == after[1] && after[1] == 33, "A setting was not saved");
		check(before[2] == after[2] && before[3] == after[3], "The date was not saved");
	}

	/** The tick time with one player in an ordinary world, during the worst weather. */
	private static void play(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed("7")).create()) {
			TestServerContext server = world.getServer();
			run(server, "difficulty peaceful", "time set 5000", "seasons set mid_winter", "seasons blizzard", "spreadplayers 448 1440 0 8 false @a",
					"seasons config set performance.chunks_per_second 1000");
			context.waitTicks(200);
			settle(context, server);
			run(server, "seasons config reset performance.chunks_per_second");
			server.runOnServer(s -> Work.resetStatistics());
			double sum = 0;
			double[] body = new double[1];
			double[] now = new double[1];
			for (int i = 0; i < 12; i++) {
				context.waitTicks(50);
				server.runOnServer(s -> {
					now[0] = Work.averageMillis();
					body[0] = Math.max(body[0], Work.averageMillis(Work.System.BODY));
				});
				// The first reading still climbs from zero.
				sum += i == 0 ? 0 : now[0] / 11;
			}
			double average = sum;
			server.runOnServer(s -> LOGGER.info("One player, blizzard: average {} ms, worst {} ms, body at most {} ms on average, {} chunks at view distance {}",
					average, Work.worstMillis(), body[0], s.overworld().getChunkSource().getLoadedChunksCount(), s.getPlayerList().getViewDistance()));
			server.runOnServer(s -> {
				for (Work.System system : Work.System.values()) {
					LOGGER.info("  {}: average {} ms, worst {} ms", system, Work.averageMillis(system), Work.worstMillis(system));
				}
			});
			world.getConnection().waitForChunksRender();
			picture(context, "play_blizzard");
			check(average < 2, "Average tick time with one player: " + average);
		}
	}

	/** Water in an ordinary world while it freezes, and the floor of a forest in autumn, both from above. */
	private static void nature(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed("7")).create()) {
			TestServerContext server = world.getServer();
			run(server, "difficulty peaceful", "gamemode spectator @a", "time set 5000", "weather clear", "gamerule minecraft:advance_weather false",
					"seasons config set performance.chunks_per_second 1000", "seasons set mid_autumn");
			look(context, server, Biomes.RIVER, 70);
			for (String date : new String[] {"early_winter 1", "early_winter 3", "early_winter 5", "mid_winter 3"}) {
				run(server, "seasons set " + date);
				settle(context, server);
				world.getConnection().waitForChunksRender();
				picture(context, "nature_ice_" + date.replace(' ', '_'));
			}
			run(server, "seasons set late_autumn");
			look(context, server, Biomes.FOREST, 30);
			settle(context, server);
			world.getConnection().waitForChunksRender();
			picture(context, "nature_leaves");
		}
	}

	private static void look(ClientGameTestContext context, TestServerContext server, ResourceKey<Biome> biome, int above) {
		server.runOnServer(s -> {
			var player = s.getPlayerList().getPlayers().getFirst();
			var found = s.overworld().findClosestBiome3d(holder -> holder.is(biome), player.blockPosition(), 3000, 32, 64);
			check(found != null, "No such biome nearby");
			player.teleportTo(s.overworld(), found.getFirst().getX() + 0.5, 63 + above, found.getFirst().getZ() + 0.5, java.util.Set.of(), 0, 75, true);
		});
		context.waitTicks(200);
	}

	/** A snowy hillside before, during and after an avalanche. */
	private static void avalanche(ClientGameTestContext context, TestServerContext server) {
		run(server, "seasons config set performance.chunks_per_second 1000", "gamemode spectator @a", "seasons set mid_autumn", "weather clear");
		server.runOnServer(s -> {
			var level = s.overworld();
			for (int x = 60; x < 124; x++) {
				for (int z = -30; z < 34; z++) {
					int hill = Math.max(0, x < 64 ? 0 : 40 - (x - 64) * 2 + (int) Math.round(3 * Math.sin(z / 5.0)));
					for (int y = 0; y < hill; y++) {
						level.setBlock(new BlockPos(x, -60 + y, z), Blocks.STONE.defaultBlockState(), 2);
					}
				}
			}
		});
		run(server, "tp @a 122 -30 2 90 30", "seasons set mid_winter");
		settle(context, server);
		picture(context, "avalanche_before");
		server.runOnServer(s -> {
			for (int z = -2; z < 3; z++) {
				Avalanches.start(s.overworld(), 68, z);
			}
		});
		for (int i = 1; i <= 4; i++) {
			context.waitTicks(i * 15);
			picture(context, "avalanche_" + i);
		}
		check(server.computeOnServer(s -> Avalanches.waiting()) == 0, "The avalanche never ended");
		run(server, "seasons config reset all", "gamemode creative @a");
	}

	/** What has to survive saving and loading: snow the mod knows as its own, a setting and the date. */
	private static void record(TestServerContext server, int[] into) {
		server.runOnServer(s -> {
			for (int x = -4; x <= 4; x++) {
				for (int z = -4; z <= 4; z++) {
					LevelChunk chunk = s.overworld().getChunk(x, z);
					into[0] += Tracked.of(chunk).count(Tracked.SNOW);
				}
			}
			into[1] = Settings.ROOF_LAYERS.whole();
			into[2] = SeasonView.SERVER.stage;
			into[3] = SeasonView.SERVER.day;
		});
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
				"setblock -15 -60 -6 living_seasons:scorched_grass", "setblock -16 -60 -6 living_seasons:dry_grass",
				"setblock -17 -60 -6 living_seasons:leaf_pile_orange[layers=8]", "setblock -18 -60 -6 living_seasons:leaf_pile_red[layers=4]");
	}

	private static void seasons(ClientGameTestContext context, TestServerContext server) {
		run(server, "seasons config set performance.chunks_per_second 1000", "gamemode spectator @a", "tp @a 0 -53 -18 0 20");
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
		run(server, "seasons set early_spring 5");
		settle(context, server);
		picture(context, "season_thaw");
		run(server, "gamemode creative @a");
	}

	/** Waits until every loaded chunk shows the current date. */
	private static void settle(ClientGameTestContext context, TestServerContext server) {
		context.waitTicks(5);
		for (int i = 0; i < 400 && server.computeOnServer(s -> Turns.waiting() + CatchUp.waiting()) > 0; i++) {
			context.waitTicks(5);
		}
		check(server.computeOnServer(s -> Turns.waiting() + CatchUp.waiting()) == 0, "Some chunks never reached the new date");
		context.waitTicks(40);
	}

	private static void show(ClientGameTestContext context, TestServerContext server, String stage, int ticks) {
		run(server, "seasons set " + stage);
		settle(context, server);
		context.waitTicks(ticks);
		check(context.computeOnClient(client -> SeasonView.CLIENT.currentStage().key()).equals(stage), "The client shows the wrong stage");
		picture(context, "season_" + stage);
	}

	/** A drift against a wall in all four colours, and every stage of the ice. */
	private static void piles(ClientGameTestContext context, TestServerContext server) {
		run(server, "seasons config set leaves.drift false", "seasons set mid_autumn", "fill -40 -60 -20 -20 -52 -4 minecraft:air", "fill -40 -61 -20 -20 -61 -4 minecraft:grass_block",
				"fill -36 -60 -8 -24 -58 -8 minecraft:oak_planks");
		String[] colours = {"orange", "red", "yellow", "brown"};
		for (int x = 0; x < 12; x++) {
			for (int z = 0; z < 6; z++) {
				int layers = Math.clamp(15 - z * 3 + (x * 5 + z * 3) % 3 - Math.abs(x - 6) / 2, 1, 16);
				run(server, "setblock " + (x - 36) + " -60 " + (-9 - z) + " living_seasons:leaf_pile_" + colours[x / 3] + "[layers=" + layers + "]");
			}
		}
		run(server, "gamemode spectator @a", "tp @a -30 -57.5 -19 0 25");
		context.waitTicks(30);
		picture(context, "leaf_piles");
		// Somebody walks through the leaves, then looks back at the path.
		run(server, "fill -40 -60 -20 -20 -57 -4 minecraft:air", "fill -36 -60 -20 -24 -60 -4 living_seasons:leaf_pile_orange[layers=5]",
				"gamemode survival @a", "tp @a -30 -60 -19.5 0 20");
		context.getInput().holdKeyFor(options -> options.keyUp, 60);
		run(server, "gamemode spectator @a", "tp @a -30 -56.5 -21 0 35");
		context.waitTicks(20);
		picture(context, "leaf_path");
		run(server, "seasons set mid_winter", "fill -40 -60 -20 -20 -57 -4 minecraft:air", "fill -36 -62 -16 -24 -61 -9 minecraft:water",
				"fill -36 -61 -16 -33 -61 -9 minecraft:ice", "fill -32 -61 -16 -29 -61 -9 living_seasons:lake_ice", "fill -28 -61 -16 -25 -61 -9 living_seasons:thin_ice",
				"setblock -27 -61 -15 living_seasons:thin_ice[cracks=1]", "setblock -27 -61 -13 living_seasons:thin_ice[cracks=2]",
				"setblock -27 -61 -11 living_seasons:thin_ice[cracks=3]", "setblock -30 -61 -13 living_seasons:lake_ice[cracks=3]", "tp @a -30 -56.5 -19 0 40");
		context.waitTicks(20);
		picture(context, "ice");
		run(server, "gamemode creative @a", "seasons config reset all");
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
		for (String biome : new String[] {"desert", "jungle", "snowy_plains"}) {
			context.setScreen(() -> null);
			run(server, "execute as @a at @a run fillbiome ~-8 -64 ~-8 ~8 -40 ~8 minecraft:" + biome);
			context.waitTicks(10);
			context.setScreen(CalendarScreen::new);
			context.waitTicks(3);
			picture(context, "calendar_" + biome);
		}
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