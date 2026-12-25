package dev.livingseasons.world;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/** The avalanche rule on an abstract grid of columns. Knows nothing about Minecraft, so it can be unit-tested. */
public final class Slides {
	public static final int UNKNOWN = Integer.MIN_VALUE;

	public interface Grid {
		/** Height of the surface in snow layers, or {@link #UNKNOWN} if the column is not loaded. */
		int height(int x, int z);

		/** Layers on top that may move. Counting may stop at the given number. */
		int loose(int x, int z, int enough);

		/** Moves up to this many layers and returns how many the target could take. */
		int move(int fromX, int fromZ, int toX, int toZ, int amount);
	}

	private static final int[] DX = {1, 1, 0, -1, -1, -1, 0, 1};
	private static final int[] DZ = {0, 1, 1, 1, 0, -1, -1, -1};

	private final LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
	private final LongOpenHashSet queued = new LongOpenHashSet();
	private int turn;
	/** The last move, for effects. */
	public int fromX;
	public int fromZ;
	public int toX;
	public int toZ;
	/** Layers of the last move. */
	public int moved;

	private static long key(int x, int z) {
		return (long) x << 32 | z & 0xFFFFFFFFL;
	}

	public void check(int x, int z, int limit) {
		long key = key(x, z);
		if (queued.size() < limit && queued.add(key)) {
			queue.enqueue(key);
		}
	}

	public boolean isEmpty() {
		return queue.isEmpty();
	}

	public int size() {
		return queue.size();
	}

	public void clear() {
		queue.clear();
		queued.clear();
	}

	/**
	 * Looks at the next column in the queue. Returns true if snow slid.
	 *
	 * @param amount layers that fall at once. Fewer fall if the slope would otherwise tip over to the other side, or if
	 *               the column would lose its thin cover.
	 */
	public boolean step(Grid grid, int difference, int minLoose, int amount, int limit) {
		long key = queue.dequeueLong();
		queued.remove(key);
		int x = (int) (key >> 32);
		int z = (int) key;
		int height = grid.height(x, z);
		if (height == UNKNOWN) {
			return false;
		}
		int loose = grid.loose(x, z, minLoose + amount);
		if (loose < minLoose) {
			return false;
		}
		int lowest = Integer.MAX_VALUE;
		int side = -1;
		// Start at a different neighbour each time so equal slopes do not all slide the same way.
		turn = turn + 3 & 7;
		for (int i = 0; i < 8; i++) {
			int n = i + turn & 7;
			int there = grid.height(x + DX[n], z + DZ[n]);
			if (there != UNKNOWN && there < lowest) {
				lowest = there;
				side = n;
			}
		}
		if (side < 0 || height - lowest < difference) {
			return false;
		}
		int cover = Math.max(1, minLoose - amount);
		moved = grid.move(x, z, x + DX[side], z + DZ[side], Math.clamp(Math.min(amount, loose - cover), 1, difference - 1));
		if (moved == 0) {
			return false;
		}
		fromX = x;
		fromZ = z;
		toX = x + DX[side];
		toZ = z + DZ[side];
		check(x, z, limit);
		check(toX, toZ, limit);
		for (int n = 0; n < 8; n++) {
			check(x + DX[n], z + DZ[n], limit);
		}
		return true;
	}
}
