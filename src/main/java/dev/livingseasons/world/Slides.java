package dev.livingseasons.world;

import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/**
 * The avalanche rule on an abstract grid of columns. Knows nothing about Minecraft, so it can be unit-tested.
 *
 * <p>A column that gets too steep drops one lump of snow onto a lower neighbour. If that lump would set the next column
 * off as well, and the ground goes downhill, the whole slope comes loose: from there a front runs over the slope, and
 * every column it reaches lets go of its snow, which runs down to where the ground is flat and settles as a gentle slope.
 */
public final class Slides {
	public static final int UNKNOWN = Integer.MIN_VALUE;

	public interface Grid {
		/** Height of the surface in snow layers, or {@link #UNKNOWN} if the column is not loaded. */
		int height(int x, int z);

		/** Layers on top that may move. Counting may stop at the given number. */
		int loose(int x, int z, int enough);

		/** Moves up to this many layers and returns how many the target could take. */
		int move(int fromX, int fromZ, int toX, int toZ, int amount);

		/** False for treetops and other places that are no slope of the land. */
		boolean firm(int x, int z);
	}

	private static final int[] DX = {1, 1, 0, -1, -1, -1, 0, 1};
	private static final int[] DZ = {0, 1, 1, 1, 0, -1, -1, -1};

	/** Layers in one block. The ground goes downhill where a neighbour is at least this much lower. */
	private static final int BLOCK = 8;
	/** Running snow crosses this many columns of a steep slope at once. */
	private static final int RUN = 4;
	/** An avalanche crosses steps in the slope up to this wide. */
	private static final int WIDEST_STEP = 2;
	/** Cost of one block for the front, straight and diagonal. Up to ROUGH more makes its edge ragged. */
	private static final int STRAIGHT = 10;
	private static final int DIAGONAL = 14;
	private static final int ROUGH = 7;

	private final LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
	private final LongOpenHashSet queued = new LongOpenHashSet();
	/** Columns of the running avalanches that have come loose, and those of them that may still have to move. */
	private final LongOpenHashSet loosened = new LongOpenHashSet();
	private final LongArrayFIFOQueue running = new LongArrayFIFOQueue();
	private final LongOpenHashSet inRunning = new LongOpenHashSet();
	/** The front: columns it reaches next, with the way it can still go and the flat steps it has just crossed. */
	private final LongArrayFIFOQueue front = new LongArrayFIFOQueue();
	private final IntArrayFIFOQueue frontReach = new IntArrayFIFOQueue();
	private int turn;
	private int lowest;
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
		return queue.isEmpty() && !isAvalanche();
	}

	/** True if {@link #step} has a column to look at. A running avalanche may have none. */
	public boolean hasSteps() {
		return !queue.isEmpty();
	}

	public int size() {
		return queue.size() + running.size() + front.size();
	}

	/** True while a slope is coming down. */
	public boolean isAvalanche() {
		return !running.isEmpty() || !front.isEmpty();
	}

	public void clear() {
		queue.clear();
		queued.clear();
		loosened.clear();
		running.clear();
		inRunning.clear();
		front.clear();
		frontReach.clear();
	}

	/** The side of the lowest neighbour, or -1 if none is known. Its height is in {@link #lowest}. */
	private int lowestSide(Grid grid, int x, int z) {
		lowest = Integer.MAX_VALUE;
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
		return side;
	}

	/**
	 * Looks at the next column in the queue. Returns true if snow slid.
	 *
	 * @param radius how far an avalanche tears the snow loose around the place where it begins, in blocks. 0 for none.
	 * @param amount layers that fall at once. Fewer fall if the slope would otherwise tip over to the other side, or if
	 *               the column would lose its thin cover.
	 */
	public boolean step(Grid grid, int difference, int minLoose, int amount, int radius, int limit) {
		if (queue.isEmpty()) {
			return false;
		}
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
		int side = lowestSide(grid, x, z);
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
		if (radius > 0 && setsOff(grid, difference, minLoose)) {
			loosen(fromX, fromZ, radius * STRAIGHT, 0);
			loosen(toX, toZ, radius * STRAIGHT, 0);
		}
		return true;
	}

	/** True if the lump that has just fallen makes the column below slide too, on ground that leads downhill. */
	private boolean setsOff(Grid grid, int difference, int minLoose) {
		int height = grid.height(toX, toZ);
		int loose = grid.loose(toX, toZ, Integer.MAX_VALUE);
		if (loose < minLoose || !grid.firm(fromX, fromZ) || !grid.firm(toX, toZ)) {
			return false;
		}
		int side = lowestSide(grid, toX, toZ);
		if (side < 0 || height - lowest < difference) {
			return false;
		}
		int nextX = toX + DX[side];
		int nextZ = toZ + DZ[side];
		int start = grid.height(fromX, fromZ) - grid.loose(fromX, fromZ, Integer.MAX_VALUE);
		int end = lowest - grid.loose(nextX, nextZ, Integer.MAX_VALUE);
		return grid.firm(nextX, nextZ) && start - end >= BLOCK && start >= height - loose;
	}

	private void loosen(int x, int z, int reach, int flat) {
		front.enqueue(key(x, z));
		frontReach.enqueue(reach << 2 | flat);
	}

	private void run(long key, int limit) {
		if ((loosened.contains(key) || loosened.size() < limit && loosened.add(key)) && inRunning.add(key)) {
			running.enqueue(key);
		}
	}

	/** Moves the front of all avalanches on by one block. */
	public void advance(Grid grid, int limit) {
		for (int left = front.size(); left > 0; left--) {
			long key = front.dequeueLong();
			int packed = frontReach.dequeueInt();
			int reach = packed >> 2;
			int flat = packed & 3;
			int x = (int) (key >> 32);
			int z = (int) key;
			if (loosened.contains(key) || loosened.size() >= limit) {
				continue;
			}
			int height = grid.height(x, z);
			if (height == UNKNOWN || !grid.firm(x, z)) {
				continue;
			}
			lowestSide(grid, x, z);
			flat = height - lowest >= BLOCK ? 0 : flat + 1;
			if (flat > WIDEST_STEP) {
				continue;
			}
			run(key, limit);
			for (int n = 0; n < 8; n++) {
				int nextX = x + DX[n];
				int nextZ = z + DZ[n];
				int rough = (nextX * 7349 ^ nextZ * 9151) >>> 3 & ROUGH;
				int rest = reach - ((n & 1) == 0 ? STRAIGHT : DIAGONAL) - rough;
				if (rest > 0 && !loosened.contains(key(nextX, nextZ))) {
					loosen(nextX, nextZ, rest, flat);
				}
			}
		}
		if (!isAvalanche()) {
			loosened.clear();
		}
	}

	/** Avalanche columns that wait to be looked at. */
	public int running() {
		return running.size();
	}

	/**
	 * Looks at the next loose column of an avalanche. Returns true if snow ran down.
	 *
	 * @param keep  layers that stay on the slope
	 * @param slope difference between neighbours from which running snow goes on. It comes to rest a little flatter.
	 */
	public boolean flow(Grid grid, int keep, int slope, int limit) {
		if (running.isEmpty()) {
			return false;
		}
		long key = running.dequeueLong();
		inRunning.remove(key);
		int x = (int) (key >> 32);
		int z = (int) key;
		int height = grid.height(x, z);
		if (height == UNKNOWN) {
			return false;
		}
		int loose = grid.loose(x, z, Integer.MAX_VALUE) - keep;
		if (loose <= 0) {
			return false;
		}
		int side = lowestSide(grid, x, z);
		if (side < 0 || height - lowest < slope) {
			return false;
		}
		int endX = x;
		int endZ = z;
		int end = lowest;
		for (int block = 0; block < RUN; block++) {
			endX += DX[side];
			endZ += DZ[side];
			end = lowest;
			// Everything on the way is torn along.
			run(key(endX, endZ), limit);
			side = lowestSide(grid, endX, endZ);
			if (side < 0 || end - lowest < BLOCK) {
				break;
			}
		}
		moved = grid.move(x, z, endX, endZ, Math.min(loose, height - end >> 1));
		if (moved == 0) {
			return false;
		}
		fromX = x;
		fromZ = z;
		toX = endX;
		toZ = endZ;
		run(key, limit);
		run(key(endX, endZ), limit);
		for (int n = 0; n < 8; n++) {
			long beside = key(x + DX[n], z + DZ[n]);
			if (loosened.contains(beside)) {
				run(beside, limit);
			} else {
				check(x + DX[n], z + DZ[n], limit);
			}
		}
		return true;
	}
}
