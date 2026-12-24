package dev.livingseasons.world;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ByteOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** Finds heat sources. A block that can be lit only counts while it is. */
public final class HeatSources {
	public static final byte NONE = 0;
	/** Torches, lanterns and candles. */
	public static final byte SMALL = 1;
	public static final byte LARGE = 2;
	private static final byte UNKNOWN = -1;

	private static final Reference2ByteOpenHashMap<BlockState> KINDS = new Reference2ByteOpenHashMap<>();

	static {
		KINDS.defaultReturnValue(UNKNOWN);
	}

	private HeatSources() {
	}

	/** Tags changed. */
	public static void clear() {
		KINDS.clear();
	}

	public static byte kind(BlockState state) {
		byte kind = KINDS.getByte(state);
		if (kind == UNKNOWN) {
			boolean unlit = state.hasProperty(BlockStateProperties.LIT) && !state.getValue(BlockStateProperties.LIT);
			kind = unlit ? NONE : state.is(Tags.SMALL_HEAT_SOURCES) ? SMALL : state.is(Tags.HEAT_SOURCES) ? LARGE : NONE;
			KINDS.put(state, kind);
		}
		return kind;
	}

	/** Counts sources in a sphere. Small sources go in the low 16 bits and large ones above. */
	public static int around(ServerLevel level, BlockPos centre, int radius) {
		int small = 0;
		int large = 0;
		int limit = radius * radius;
		int cx = centre.getX();
		int cy = centre.getY();
		int cz = centre.getZ();
		for (int sx = SectionPos.blockToSectionCoord(cx - radius); sx <= SectionPos.blockToSectionCoord(cx + radius); sx++) {
			for (int sz = SectionPos.blockToSectionCoord(cz - radius); sz <= SectionPos.blockToSectionCoord(cz + radius); sz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(sx, sz);
				if (chunk == null) {
					continue;
				}
				for (int sy = SectionPos.blockToSectionCoord(cy - radius); sy <= SectionPos.blockToSectionCoord(cy + radius); sy++) {
					int index = chunk.getSectionIndexFromSectionY(sy);
					if (index < 0 || index >= chunk.getSections().length) {
						continue;
					}
					LevelChunkSection section = chunk.getSection(index);
					// The palette check rules out almost every section without looking at its blocks.
					if (section.hasOnlyAir() || !section.maybeHas(state -> kind(state) != NONE)) {
						continue;
					}
					for (int y = Math.max(cy - radius, sy << 4); y <= Math.min(cy + radius, (sy << 4) + 15); y++) {
						for (int z = Math.max(cz - radius, sz << 4); z <= Math.min(cz + radius, (sz << 4) + 15); z++) {
							for (int x = Math.max(cx - radius, sx << 4); x <= Math.min(cx + radius, (sx << 4) + 15); x++) {
								int distance = (x - cx) * (x - cx) + (y - cy) * (y - cy) + (z - cz) * (z - cz);
								if (distance <= limit) {
									byte kind = kind(section.getBlockState(x & 15, y & 15, z & 15));
									if (kind == SMALL) {
										small++;
									} else if (kind == LARGE) {
										large++;
									}
								}
							}
						}
					}
				}
			}
		}
		return Math.min(large, 0x7FFF) << 16 | Math.min(small, 0xFFFF);
	}

	/** The same count for a list of positions that belong to a room. */
	static int among(LongArrayList small, LongArrayList large, BlockPos centre, int radius) {
		return Math.min(near(large, centre, radius), 0x7FFF) << 16 | near(small, centre, radius);
	}

	private static int near(LongArrayList positions, BlockPos centre, int radius) {
		int count = 0;
		for (int i = 0; i < positions.size(); i++) {
			long pos = positions.getLong(i);
			long dx = BlockPos.getX(pos) - centre.getX();
			long dy = BlockPos.getY(pos) - centre.getY();
			long dz = BlockPos.getZ(pos) - centre.getZ();
			if (dx * dx + dy * dy + dz * dz <= (long) radius * radius) {
				count++;
			}
		}
		return count;
	}
}