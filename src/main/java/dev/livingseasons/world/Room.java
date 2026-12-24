package dev.livingseasons.world;

import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;

/** The result of one flood fill. Players in the same room share it. */
public final class Room {
	/** False if the fill got out into the open or grew too large. */
	public final boolean enclosed;
	final LongOpenHashSet cells;
	final LongArrayList smallHeat;
	final LongArrayList largeHeat;
	final LongArrayList coolers;
	long lastUsed;

	Room(boolean enclosed, LongOpenHashSet cells, LongArrayList smallHeat, LongArrayList largeHeat, LongArrayList coolers) {
		this.enclosed = enclosed;
		this.cells = cells;
		this.smallHeat = smallHeat;
		this.largeHeat = largeHeat;
		this.coolers = coolers;
	}

	public int size() {
		return cells.size();
	}

	public boolean contains(BlockPos pos) {
		return cells.contains(pos.asLong());
	}

	/** Heat sources anywhere in the room, with the limit for small ones applied. */
	public int heatSources() {
		return Math.min(smallHeat.size(), Settings.HEAT_SMALL_LIMIT.whole()) + largeHeat.size();
	}

	public boolean isHeated() {
		return enclosed && Settings.HEAT_ROOM.on() && heatSources() >= Settings.HEAT_ROOM_NEEDED.whole();
	}

	/** True if a running cooler in this room reaches the given place. */
	public boolean isCooled(BlockPos pos) {
		long range = Settings.MACHINE_RANGE.whole();
		for (int i = 0; enclosed && i < coolers.size(); i++) {
			if (BlockPos.of(coolers.getLong(i)).distSqr(pos) <= range * range) {
				return true;
			}
		}
		return false;
	}
}