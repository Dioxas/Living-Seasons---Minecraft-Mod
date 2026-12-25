package dev.livingseasons.client;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.livingseasons.world.Work;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Measures frame times of the real client in an ordinary world while the season races ahead: gradlew runFrames. Unlike
 * the client game test, client and server run freely next to each other here, as they do for a player.
 */
public final class MeasureFrames implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("living_seasons_measure");

	private record Phase(String name, int seconds, String... commands) {
	}

	/** Flies over new land in winter and looks for chunks that show up bare and turn white afterwards. */
	private static final String FLIGHT = "flight over new land";
	private static final long WATCH = 3_000_000_000L;

	private record Arrival(LevelChunk chunk, int snow, long time) {
	}

	private final ArrayDeque<Arrival> arrivals = new ArrayDeque<>();
	private int arrived;
	private int popped;

	private static final Phase[] PHASES = {
		new Phase("load", 40, "gamerule minecraft:spawn_mobs false", "time set 5000", "spreadplayers 448 1440 0 8 false @a", "execute as @a at @a run tp @a ~ ~25 ~ 0 35",
				"seasons set early_summer", "weather clear"),
		new Phase("summer, normal speed", 8),
		new Phase("snowfall, normal speed", 12, "seasons set mid_winter", "weather rain"),
		new Phase(FLIGHT, 16),
		new Phase("autumn, tick rate 10000", 14, "weather clear", "seasons set mid_autumn", "tick rate 10000"),
		new Phase("snowfall, tick rate 10000", 14, "seasons set mid_winter", "weather rain"),
		new Phase("thaw, tick rate 10000", 14, "seasons set early_spring", "weather clear"),
		new Phase("summer, tick rate 10000", 10, "seasons set early_summer"),
	};

	private int phase = -1;
	private boolean creating;
	private long phaseEnds;
	private long last;
	private double[] frames = new double[200_000];
	private int count;
	private volatile int serverTicks;
	private volatile double modMillis;
	private volatile double worstMillis;

	@Override
	public void onInitializeClient() {
		if (!Boolean.getBoolean("living_seasons.frames")) {
			return;
		}
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
		LevelExtractionEvents.END_EXTRACTION.register(context -> frame());
		ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
			if (isFlying()) {
				arrivals.add(new Arrival(chunk, snow(chunk), System.nanoTime()));
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			serverTicks++;
			modMillis = Work.averageMillis();
			worstMillis = Work.worstMillis();
		});
	}

	private boolean isFlying() {
		return phase >= 0 && phase < PHASES.length && PHASES[phase].name.equals(FLIGHT);
	}

	/** Columns of a chunk with snow on top. */
	private static int snow(LevelChunk chunk) {
		int columns = 0;
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int i = 0; i < 256; i++) {
			int x = chunk.getPos().getBlockX(i & 15);
			int z = chunk.getPos().getBlockZ(i >> 4);
			columns += chunk.getBlockState(at.set(x, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 1, z)).is(Blocks.SNOW) ? 1 : 0;
		}
		return columns;
	}

	private void fly(Minecraft client) {
		MinecraftServer server = client.getSingleplayerServer();
		server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "execute as @a at @a run tp @a ~1 ~ ~"));
		while (!arrivals.isEmpty() && System.nanoTime() - arrivals.peek().time > WATCH) {
			Arrival arrival = arrivals.poll();
			arrived++;
			popped += snow(arrival.chunk) - arrival.snow > 64 ? 1 : 0;
		}
	}

	private void frame() {
		long now = System.nanoTime();
		if (last != 0 && count < frames.length) {
			frames[count++] = (now - last) / 1e6;
		}
		last = now;
	}

	private void tick(Minecraft client) {
		if (client.player == null) {
			create(client);
			return;
		}
		if (client.gui.screen() != null) {
			client.gui.setScreen(null);
		}
		if (isFlying()) {
			fly(client);
		}
		if (System.nanoTime() < phaseEnds) {
			return;
		}
		if (phase >= 0) {
			report();
			if (isFlying()) {
				LOGGER.info("MEASURE     new chunks on screen: {}, turned white afterwards: {}", arrived, popped);
			}
		}
		phase++;
		if (phase == PHASES.length) {
			LOGGER.info("MEASURE done");
			client.stop();
			phaseEnds = Long.MAX_VALUE;
			return;
		}
		Phase next = PHASES[phase];
		MinecraftServer server = client.getSingleplayerServer();
		server.execute(() -> {
			Work.resetStatistics();
			for (String command : next.commands) {
				server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
			}
		});
		phaseEnds = System.nanoTime() + next.seconds * 1_000_000_000L;
		count = 0;
		last = 0;
		serverTicks = 0;
	}

	private void create(Minecraft client) {
		if (client.gui.screen() instanceof TitleScreen && !creating) {
			creating = true;
			client.options.pauseOnLostFocus = false;
			client.options.renderDistance().set(16);
			client.options.simulationDistance().set(12);
			client.options.enableVsync().set(false);
			client.options.framerateLimit().set(260);
			client.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
			CreateWorldScreen.openFresh(client, () -> { });
		} else if (client.gui.screen() instanceof CreateWorldScreen screen) {
			screen.getUiState().setSeed("7");
			screen.getUiState().setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
			screen.getUiState().setAllowCommands(true);
			String create = net.minecraft.network.chat.Component.translatable("selectWorld.create").getString();
			for (var child : screen.children()) {
				if (child instanceof Button button && button.getMessage().getString().equals(create)) {
					button.onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0, false));
					return;
				}
			}
		}
	}

	private void report() {
		double[] sorted = Arrays.copyOf(frames, count);
		Arrays.sort(sorted);
		double sum = Arrays.stream(sorted).sum();
		long stutters = Arrays.stream(sorted).filter(t -> t > 50).count();
		int slowest = Math.max(1, count / 100);
		double low = Arrays.stream(sorted, count - slowest, count).average().orElse(0);
		LOGGER.info(String.format(Locale.ROOT, "MEASURE %-28s %.0f fps, slowest 1%% of frames %.1f ms, worst %.1f ms, over 50 ms: %d | server %.0f ticks/s, mod %.2f ms per tick, worst %.1f",
				PHASES[phase].name, count * 1000 / sum, low, count == 0 ? 0 : sorted[count - 1], stutters, serverTicks * 1000 / sum, modMillis, worstMillis));
	}
}
