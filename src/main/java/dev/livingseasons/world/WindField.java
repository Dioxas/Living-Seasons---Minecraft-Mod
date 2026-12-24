package dev.livingseasons.world;

import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** How exposed a place is to the wind, from obstacles upwind. Cached on a grid of 4x4 columns. */
public final class WindField {
	private static final int CELL = 4;
	private static final int[] DISTANCES = {4, 8, 13, 19, 27};
	/** An obstacle this steep (height over distance) blocks the wind completely. */
	private static final double FULL_BLOCK = 1.1;
	private static final int REACH = 28;
	private static final int SECTORS = 16;
	private static final int LIMIT = 65536;
	/** What still reaches the ground under a closed canopy or roof. */
	private static final double UNDER_COVER = 0.06;

	private static final Long2FloatOpenHashMap CACHE = new Long2FloatOpenHashMap();
	private static int sector = -1;

	static {
		CACHE.defaultReturnValue(-1);
	}

	private WindField() {
	}

	static void clear() {
		CACHE.clear();
		sector = -1;
	}

	private static long cell(int x, int z) {
		return (long) Math.floorDiv(x, CELL) << 32 | Math.floorDiv(z, CELL) & 0xFFFFFFFFL;
	}

	/** 0 is fully sheltered, 1 fully open. */
	public static double exposure(ServerLevel level, int x, int y, int z) {
		int now = Math.floorMod((int) Math.round(SeasonView.SERVER.windAngle / (Math.PI * 2) * SECTORS), SECTORS);
		if (now != sector || CACHE.size() > LIMIT) {
			CACHE.clear();
			sector = now;
		}
		long key = cell(x, z);
		float cached = CACHE.get(key);
		if (cached < 0) {
			cached = (float) measure(level, x, z);
			CACHE.put(key, cached);
		}
		if (y < height(level, x, z, y) - 1) {
			return Math.min(cached, 1 - (1 - UNDER_COVER) * Settings.WIND_FOREST.get());
		}
		return cached;
	}

	private static double measure(ServerLevel level, int x, int z) {
		double angle = sector * Math.PI * 2 / SECTORS;
		double upX = Math.sin(angle);
		double upZ = -Math.cos(angle);
		int here = height(level, x, z, level.getSeaLevel());
		double steepest = 0;
		for (int distance : DISTANCES) {
			int there = height(level, x + (int) Math.round(upX * distance), z + (int) Math.round(upZ * distance), here);
			steepest = Math.max(steepest, (there - here) / (double) distance);
		}
		double open = 1 - Math.min(1, steepest / FULL_BLOCK);
		double altitude = Math.clamp((here - level.getSeaLevel()) / 100.0, 0.0, 1.0);
		return Math.clamp(open * (0.8 + 0.2 * altitude), 0.0, 1.0);
	}

	/** Surface height from a loaded chunk, or the fallback. Never loads a chunk. */
	private static int height(ServerLevel level, int x, int z, int fallback) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
		return chunk == null ? fallback : chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1;
	}

	/** Wind speed that reaches this place right now. */
	public static double speed(ServerLevel level, int x, int y, int z) {
		double wind = SeasonView.SERVER.windSpeed;
		return wind <= 0 ? 0 : wind * exposure(level, x, y, z);
	}

	static void changed(BlockPos pos) {
		if (CACHE.isEmpty()) {
			return;
		}
		for (int x = pos.getX() - REACH; x <= pos.getX() + REACH; x += CELL) {
			for (int z = pos.getZ() - REACH; z <= pos.getZ() + REACH; z += CELL) {
				CACHE.remove(cell(x, z));
			}
		}
	}
}