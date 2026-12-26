package dev.livingseasons.world;

import dev.livingseasons.season.Climate;
import dev.livingseasons.season.Foliage;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * What the columns of one chunk need to know about the land around them: how far away the shore is and which climates
 * meet here. Both look across chunk borders, so ice and snow never show the outline of a chunk or of a biome.
 */
final class Surroundings {
	/** Chunks in each direction that always exist, at least as finished terrain, around a chunk that players can see. */
	private static final int CERTAIN = 2;
	private static final int WIDEST = 4;
	/** Steps of the distance map: straight and diagonal, in thirds of a block. */
	private static final int STRAIGHT = 3;
	private static final int DIAGONAL = 4;
	private static final int FAR = 1 << 20;
	/** Bays and tongues in the edge of the ice are about this wide. */
	private static final int WAVE = 20;
	private static final int WAVE_SEED = 77;
	/** Biomes come in cells of four blocks. Climates are averaged over this many cells to each side. */
	private static final int CELL = 4;
	private static final int BLUR = 3;
	/** Cells around the chunk whose average is needed, and the width of both grids. */
	private static final int RIM = 2;
	private static final int BLURRED = 16 / CELL + 2 * RIM;
	private static final int CELLS = BLURRED + 2 * BLUR;
	/** Borders between climates wander by up to this many blocks, or they would follow the square cells. */
	private static final double BEND = 5;
	private static final int BEND_WIDTH = 14;
	/** Beaches belong to the climate of whatever lies around them, or water beside a beach would never freeze. */
	private static final int BEACH = -1;
	private static final int OCEAN = Climate.OCEAN.ordinal();
	private static final int MOST_KNOWN = 8192;

	/** One bit for each column of a chunk that is land. */
	private record Land(short[] rows, boolean anyWater, int stamp) {
	}

	private static final Long2ObjectOpenHashMap<Surroundings> KNOWN = new Long2ObjectOpenHashMap<>();
	private static final Long2ObjectOpenHashMap<Land> LAND = new Long2ObjectOpenHashMap<>();
	private static final int[] DISTANCE = new int[(2 * WIDEST + 1) * (2 * WIDEST + 1) * 256];
	private static final int[] GROUPS = new int[CELLS * CELLS];
	private static final float[] AVERAGE = new float[BLURRED * BLURRED];
	private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
	private static int stamps;

	/** False if land was missing that is needed for a final answer. */
	boolean complete = true;
	private int stamp;
	private int reach;
	/** The only climate around here, or -1 if there are several. */
	private int single = -1;
	/** Share of each climate in the land around each column, or null for a climate that is not here. */
	private final float[][] shares = new float[Climate.COUNT][];
	/** Blocks to the shore, stretched here and there so that the edge of the ice winds. Null without water. */
	private float[] shore;

	private Surroundings() {
	}

	static void clear() {
		KNOWN.clear();
		LAND.clear();
	}

	static void unloaded(ServerLevel level, LevelChunk chunk) {
		if (level == level.getServer().overworld()) {
			KNOWN.remove(chunk.getPos().pack());
			LAND.remove(chunk.getPos().pack());
		}
	}

	/** Called for every block change: water or ground may have come or gone. */
	static void changed(BlockPos pos, BlockState from, BlockState to) {
		boolean wet = isWet(from);
		if (wet != isWet(to) || !wet && from.is(BlockTags.BLOCKS_MOTION_IN_HEIGHTMAP) != to.is(BlockTags.BLOCKS_MOTION_IN_HEIGHTMAP)
				&& !(from.getBlock() instanceof LeavesBlock) && !(to.getBlock() instanceof LeavesBlock)) {
			LAND.remove(net.minecraft.world.level.ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
		}
	}

	private static boolean isWet(BlockState state) {
		return state.getFluidState().is(FluidTags.WATER) || LakeIce.stage(state) > 0;
	}

	static Surroundings of(ServerLevel level, LevelChunk chunk) {
		long key = chunk.getPos().pack();
		Surroundings known = KNOWN.get(key);
		if (known != null && known.complete && known.isCurrent(level, chunk)) {
			return known;
		}
		if (LAND.size() > MOST_KNOWN) {
			clear();
		}
		Surroundings result = new Surroundings();
		result.climates(level, chunk);
		result.distances(level, chunk);
		KNOWN.put(key, result);
		return result;
	}

	private static int reach() {
		return Math.clamp(Settings.ICE_SHORE.whole() + 15 >> 4, 1, WIDEST);
	}

	private boolean isCurrent(ServerLevel level, LevelChunk chunk) {
		int x = chunk.getPos().x();
		int z = chunk.getPos().z();
		if (shore == null) {
			Land own = land(level, x, z);
			return own != null && !own.anyWater;
		}
		if (reach != reach()) {
			return false;
		}
		for (int dx = -reach; dx <= reach; dx++) {
			for (int dz = -reach; dz <= reach; dz++) {
				Land land = land(level, x + dx, z + dz);
				if (land != null && land.stamp > stamp) {
					return false;
				}
			}
		}
		return true;
	}

	/** The chunk if it is there, even if it is still being finished. Never loads or waits. */
	private static ChunkAccess chunk(ServerLevel level, int x, int z) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
		return chunk != null ? chunk : level.getChunkSource().getChunkForLighting(x, z) instanceof ChunkAccess unfinished ? unfinished : null;
	}

	private static Land land(ServerLevel level, int x, int z) {
		long key = net.minecraft.world.level.ChunkPos.pack(x, z);
		Land land = LAND.get(key);
		if (land != null) {
			return land;
		}
		ChunkAccess chunk = chunk(level, x, z);
		if (chunk == null) {
			return null;
		}
		short[] rows = new short[16];
		boolean water = false;
		for (int i = 0; i < 256; i++) {
			int blockX = (x << 4) + (i & 15);
			int blockZ = (z << 4) + (i >> 4);
			AT.set(blockX, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ), blockZ);
			if (isWet(chunk.getBlockState(AT))) {
				water = true;
			} else {
				rows[i >> 4] |= (short) (1 << (i & 15));
			}
		}
		land = new Land(rows, water, ++stamps);
		LAND.put(key, land);
		return land;
	}

	private void climates(ServerLevel level, LevelChunk chunk) {
		int minX = chunk.getPos().getMinBlockX();
		int minZ = chunk.getPos().getMinBlockZ();
		int first = BEACH;
		boolean same = true;
		for (int i = 0; i < GROUPS.length; i++) {
			int x = minX + (i % CELLS - RIM - BLUR) * CELL;
			int z = minZ + (i / CELLS - RIM - BLUR) * CELL;
			ChunkAccess there = x >> 4 == chunk.getPos().x() && z >> 4 == chunk.getPos().z() ? chunk : chunk(level, x >> 4, z >> 4);
			int group = BEACH;
			if (there == null) {
				complete = false;
			} else {
				// At the surface there, so that every chunk gets the same answer for this cell.
				int y = there.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1;
				Holder<Biome> biome = there.getBiome(x, y, z);
				group = Climate.group(biome).ordinal();
				if (group == OCEAN && (biome.is(BiomeTags.IS_BEACH) || biome.is(Biomes.STONY_SHORE))) {
					group = BEACH;
				}
			}
			if (first == BEACH) {
				first = group;
			}
			same &= group == BEACH || group == first;
			GROUPS[i] = group;
		}
		if (same) {
			single = first == BEACH ? OCEAN : first;
			return;
		}
		for (int climate = 0; climate < Climate.COUNT; climate++) {
			if (average(climate)) {
				float[] share = new float[256];
				for (int i = 0; i < 256; i++) {
					share[i] = between(minX + (i & 15), minZ + (i >> 4), i & 15, i >> 4);
				}
				shares[climate] = share;
			}
		}
	}

	/** Share of a climate around each cell, where near cells count more. False if there is none of it. */
	private static boolean average(int climate) {
		boolean any = false;
		for (int i = 0; i < AVERAGE.length; i++) {
			float sum = 0;
			float all = 0;
			for (int dz = -BLUR; dz <= BLUR; dz++) {
				for (int dx = -BLUR; dx <= BLUR; dx++) {
					float weight = (BLUR + 1 - Math.abs(dx)) * (BLUR + 1 - Math.abs(dz));
					int group = GROUPS[(i / BLURRED + BLUR + dz) * CELLS + i % BLURRED + BLUR + dx];
					if (group != BEACH) {
						all += weight;
						sum += group == climate ? weight : 0;
					}
				}
			}
			AVERAGE[i] = all > 0 ? sum / all : climate == OCEAN ? 1 : 0;
			any |= AVERAGE[i] > 0;
		}
		return any;
	}

	/** The average between the middles of the four nearest cells, at a place a little beside the column. */
	private static float between(int x, int z, int inX, int inZ) {
		double cellX = (inX + 0.5 + BEND * (2 * Foliage.patches(x, z, BEND_WIDTH, WAVE_SEED + 2) - 1)) / CELL + RIM - 0.5;
		double cellZ = (inZ + 0.5 + BEND * (2 * Foliage.patches(x, z, BEND_WIDTH, WAVE_SEED + 4) - 1)) / CELL + RIM - 0.5;
		int fromX = (int) cellX;
		int fromZ = (int) cellZ;
		float partX = (float) (cellX - fromX);
		float partZ = (float) (cellZ - fromZ);
		int at = fromZ * BLURRED + fromX;
		float north = AVERAGE[at] + (AVERAGE[at + 1] - AVERAGE[at]) * partX;
		float south = AVERAGE[at + BLURRED] + (AVERAGE[at + BLURRED + 1] - AVERAGE[at + BLURRED]) * partX;
		return north + (south - north) * partZ;
	}

	/** Two sweeps over the chunk and the land around it, which leave the distance to the nearest shore everywhere. */
	private void distances(ServerLevel level, LevelChunk chunk) {
		int chunkX = chunk.getPos().x();
		int chunkZ = chunk.getPos().z();
		Land own = land(level, chunkX, chunkZ);
		if (own == null || !own.anyWater) {
			return;
		}
		reach = reach();
		int size = 16 * (2 * reach + 1);
		for (int dz = -reach; dz <= reach; dz++) {
			for (int dx = -reach; dx <= reach; dx++) {
				Land land = land(level, chunkX + dx, chunkZ + dz);
				if (land == null && Math.max(Math.abs(dx), Math.abs(dz)) <= CERTAIN) {
					complete = false;
				}
				int corner = (dz + reach) * 16 * size + (dx + reach) * 16;
				for (int i = 0; i < 256; i++) {
					DISTANCE[corner + (i >> 4) * size + (i & 15)] = land != null && (land.rows[i >> 4] >> (i & 15) & 1) != 0 ? 0 : FAR;
				}
			}
		}
		stamp = stamps;
		for (int z = 0; z < size; z++) {
			for (int x = 0; x < size; x++) {
				int at = z * size + x;
				int best = DISTANCE[at];
				if (x > 0) {
					best = Math.min(best, DISTANCE[at - 1] + STRAIGHT);
				}
				if (z > 0) {
					best = Math.min(best, DISTANCE[at - size] + STRAIGHT);
					best = x > 0 ? Math.min(best, DISTANCE[at - size - 1] + DIAGONAL) : best;
					best = x < size - 1 ? Math.min(best, DISTANCE[at - size + 1] + DIAGONAL) : best;
				}
				DISTANCE[at] = best;
			}
		}
		for (int z = size - 1; z >= 0; z--) {
			for (int x = size - 1; x >= 0; x--) {
				int at = z * size + x;
				int best = DISTANCE[at];
				if (x < size - 1) {
					best = Math.min(best, DISTANCE[at + 1] + STRAIGHT);
				}
				if (z < size - 1) {
					best = Math.min(best, DISTANCE[at + size] + STRAIGHT);
					best = x > 0 ? Math.min(best, DISTANCE[at + size - 1] + DIAGONAL) : best;
					best = x < size - 1 ? Math.min(best, DISTANCE[at + size + 1] + DIAGONAL) : best;
				}
				DISTANCE[at] = best;
			}
		}
		shore = new float[256];
		for (int i = 0; i < 256; i++) {
			double blocks = DISTANCE[(reach * 16 + (i >> 4)) * size + reach * 16 + (i & 15)] / (double) STRAIGHT;
			if (blocks > 1) {
				int x = chunk.getPos().getBlockX(i & 15);
				int z = chunk.getPos().getBlockZ(i >> 4);
				blocks = 1 + (blocks - 1) * (0.65 + 0.7 * Foliage.patches(x, z, WAVE, WAVE_SEED));
			}
			shore[i] = (float) blocks;
		}
	}

	static int column(int x, int z) {
		return (z & 15) << 4 | x & 15;
	}

	/** Blocks to the shore, 1 right beside it. */
	double shore(int column) {
		return shore == null ? FAR : Math.max(1, shore[column]);
	}

	/** How much of the land around the column has this climate, from 0 to 1. */
	double share(int column, int climate) {
		return single >= 0 ? climate == single ? 1 : 0 : shares[climate] == null ? 0 : shares[climate][column];
	}

	/** Air temperature that changes gradually from one climate to the next. */
	double air(int column, double year, int y, int seaLevel) {
		if (single >= 0) {
			return Climate.airTemperature(year, single, y, seaLevel);
		}
		double sum = 0;
		for (int climate = 0; climate < shares.length; climate++) {
			if (shares[climate] != null && shares[climate][column] > 0) {
				sum += shares[climate][column] * Climate.airTemperature(year, climate, y, seaLevel);
			}
		}
		return sum;
	}
}
