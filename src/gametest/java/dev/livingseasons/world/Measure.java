package dev.livingseasons.world;

import java.util.Arrays;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.livingseasons.season.Climate;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.Biomes;

/** Measures the mod on a real dedicated server with real terrain: gradlew runMeasure. The numbers end up in the log. */
public final class Measure implements ModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("living_seasons_measure");
	/** As many chunks as one player keeps ticking at render distance 10. */
	private static final int RADIUS = 10;

	private record Phase(String name, int ticks, String... commands) {
	}

	private static final Phase[] PHASES = {
		// Ticks race here, so the limit per real second would hide most of the work. Nobody is near, so every chunk would
		// wait 4,000 ticks for its turn; ten times as many turns bring them into each phase.
		new Phase("load", 600, "seasons config reset all", "seasons config set performance.chunks_per_second 1000", "seasons config set performance.column_samples 10"),
		new Phase("early_spring", 900, "seasons set early_spring", "weather rain"),
		new Phase("mid_spring", 900, "seasons set mid_spring", "weather clear"),
		new Phase("late_spring", 900, "seasons set late_spring", "weather rain"),
		new Phase("early_summer", 900, "seasons set early_summer", "weather clear"),
		new Phase("mid_summer", 900, "seasons set mid_summer"),
		new Phase("late_summer", 900, "seasons set late_summer"),
		new Phase("early_autumn", 900, "seasons set early_autumn"),
		new Phase("mid_autumn", 900, "seasons set mid_autumn"),
		new Phase("late_autumn", 900, "seasons set late_autumn"),
		new Phase("early_winter", 900, "seasons set early_winter", "weather rain"),
		new Phase("mid_winter", 900, "seasons set mid_winter"),
		new Phase("late_winter", 900, "seasons set late_winter"),
		new Phase("blizzard, snow 10x", 1500, "seasons set mid_winter", "seasons blizzard", "seasons config set snow.speed 10"),
		new Phase("melt 10x", 1500, "seasons set mid_spring", "weather clear", "seasons config set snow.melt_speed 10"),
		new Phase("wildfire", 1200, "seasons set mid_summer", "seasons config set fire.spread.summer 20", "FIRE"),
		new Phase("late autumn, leaves 5x", 900, "seasons set late_autumn", "seasons config set leaves.pile_rate 5"),
	};

	private int middleX;
	private int middleZ;
	private int phase = -1;
	private boolean ready;
	private int tick;
	private double[] times = new double[0];
	private double[] perSystem;
	private long memory;

	@Override
	public void onInitialize() {
		if (!Boolean.getBoolean("living_seasons.measure")) {
			return;
		}
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			run(server, "gamerule minecraft:spawn_mobs false");
			// There is no player here for fire to spread around.
			run(server, "gamerule minecraft:fire_spread_radius_around_player -1");
			// Steep hills with trees, the hardest ground for this mod: slides, leaves and fire all have something to do.
			var found = server.overworld().findClosestBiome3d(biome -> biome.is(Biomes.WINDSWEPT_FOREST), BlockPos.ZERO, 6400, 32, 64);
			if (found != null) {
				middleX = found.getFirst().getX() >> 4;
				middleZ = found.getFirst().getZ() >> 4;
			}
			LOGGER.info("MEASURE around chunk {}, {}, biome found: {}", middleX, middleZ, found != null);
			int x = middleX * 16;
			int z = middleZ * 16;
			run(server, String.format(Locale.ROOT, "forceload add %d %d %d %d", x - RADIUS * 16, z - RADIUS * 16, x + RADIUS * 16, z));
			run(server, String.format(Locale.ROOT, "forceload add %d %d %d %d", x - RADIUS * 16, z + 16, x + RADIUS * 16, z + RADIUS * 16));
			ready = true;
		});
		ServerTickEvents.END_SERVER_TICK.register(this::tick);
	}

	private void tick(MinecraftServer server) {
		if (phase < 0 && ready) {
			// Not while the server starts: the mod loads its settings then and would undo the first commands.
			next(server);
			return;
		}
		if (phase < 0 || phase >= PHASES.length) {
			return;
		}
		times[tick] = Work.worstMillis();
		for (Work.System system : Work.System.values()) {
			perSystem[system.ordinal()] += Work.worstMillis(system);
		}
		if (times[tick] > 8) {
			StringBuilder slow = new StringBuilder();
			for (Work.System system : Work.System.values()) {
				if (Work.worstMillis(system) > 0.2) {
					slow.append(String.format(Locale.ROOT, " %s %.2f", system.name().toLowerCase(Locale.ROOT), Work.worstMillis(system)));
				}
			}
			LOGGER.info("SLOW tick {} of {}:{}", tick, PHASES[phase].name, slow);
		}
		Work.resetStatistics();
		if (++tick == times.length) {
			report(server);
			next(server);
		}
	}

	/** What the mod has placed so far, as proof that there was something to measure. */
	private String world(MinecraftServer server) {
		int chunks = 0;
		int ticking = 0;
		int temperate = 0;
		int[] placed = new int[5];
		var level = server.overworld();
		for (int x = -RADIUS; x <= RADIUS; x++) {
			for (int z = -RADIUS; z <= RADIUS; z++) {
				var chunk = level.getChunkSource().getChunkNow(middleX + x, middleZ + z);
				if (chunk == null) {
					continue;
				}
				chunks++;
				ticking += level.shouldTickBlocksAt(chunk.getPos().pack()) ? 1 : 0;
				temperate += Climate.group(level.getBiome(chunk.getPos().getMiddleBlockPosition(80))) == Climate.TEMPERATE ? 1 : 0;
				Tracked tracked = Tracked.of(chunk);
				placed[0] += tracked.count(Tracked.SNOW);
				placed[1] += tracked.count(Tracked.PILE);
				placed[2] += tracked.count(Tracked.ICE);
				placed[3] += tracked.count(Tracked.WATER);
				placed[4] += tracked.count(Tracked.SOIL);
			}
		}
		return chunks + " chunks, " + ticking + " ticking, " + temperate + " temperate; snow, piles, ice, meltwater, changed soil " + Arrays.toString(placed);
	}

	private void report(MinecraftServer server) {
		double sum = Arrays.stream(times).sum();
		long slow = Arrays.stream(times).filter(t -> t > 10).count();
		double[] sorted = times.clone();
		Arrays.sort(sorted);
		StringBuilder systems = new StringBuilder();
		for (Work.System system : Work.System.values()) {
			double average = perSystem[system.ordinal()] / times.length;
			if (average >= 0.01) {
				systems.append(String.format(Locale.ROOT, " %s %.2f", system.name().toLowerCase(Locale.ROOT), average));
			}
		}
		LOGGER.info(String.format(Locale.ROOT, "MEASURE %-24s average %.2f ms, 99%% %.2f, worst %.2f, over 10 ms: %d, queues %d/%d/%d |%s", PHASES[phase].name,
				sum / times.length, sorted[times.length * 99 / 100], sorted[times.length - 1], slow, Avalanches.waiting(), Meltwater.waiting(), CatchUp.waiting(),
				systems));
		LOGGER.info("MEASURE     world: {}", world(server));
		if (PHASES[phase].name.equals("load")) {
			memory = used();
		} else if (PHASES[phase].name.equals("late_winter")) {
			LOGGER.info("MEASURE memory after the first load {} MB, after the year {} MB", memory, used());
		}
	}

	/** Summer without the snow that the jumps between the stages left behind. */
	private void clearSnow(MinecraftServer server) {
		var level = server.overworld();
		for (int x = (middleX - RADIUS) * 16; x < (middleX + RADIUS + 1) * 16; x++) {
			for (int z = (middleZ - RADIUS) * 16; z < (middleZ + RADIUS + 1) * 16; z++) {
				var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
				if (chunk != null) {
					SnowCover.remove(level, chunk, x, z, 1000);
				}
			}
		}
	}

	private static long used() {
		System.gc();
		return (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20;
	}

	private void next(MinecraftServer server) {
		phase++;
		tick = 0;
		if (phase == PHASES.length) {
			LOGGER.info("MEASURE done, {} chunks forced", (2 * RADIUS + 1) * (2 * RADIUS + 1));
			server.halt(false);
			return;
		}
		times = new double[PHASES[phase].ticks];
		perSystem = new double[Work.System.values().length];
		for (String command : PHASES[phase].commands) {
			if (command.equals("FIRE")) {
				clearSnow(server);
				for (int i = 0; i < 24; i++) {
					run(server, "execute positioned " + (middleX * 16 + i % 6 * 40 - 100) + " 0 " + (middleZ * 16 + i / 6 * 50 - 75)
							+ " positioned over motion_blocking run fill ~-1 ~ ~-1 ~1 ~ ~1 minecraft:fire");
				}
			} else {
				run(server, command);
			}
		}
		server.tickRateManager().requestGameToSprint(times.length + 5);
	}

	private static void run(MinecraftServer server, String command) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
	}
}