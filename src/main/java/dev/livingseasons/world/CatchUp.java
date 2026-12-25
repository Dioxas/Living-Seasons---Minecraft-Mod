package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.season.Calendar;
import dev.livingseasons.season.Climate;
import dev.livingseasons.season.Curves;
import dev.livingseasons.season.Foliage;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.ints.Int2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Brings a chunk that was unloaded for long, or is new, to today's state in one step. Snow and ice come from the same
 * curves the live simulation follows, not from replaying the missed days.
 */
public final class CatchUp {
	/** Shorter absences are left to the live simulation. */
	private static final long MISSED = Calendar.TICKS_PER_DAY / 2;
	private static final int STEPS = 144;
	private static final double DAYS_PER_STEP = 72.0 / STEPS;
	/** Blocks the ice moves away from the shore per day of frost, and days until it reaches the next stages. */
	private static final double ICE_REACH = 10;
	private static final double LAKE_AFTER = 1;
	private static final double DEEP_AFTER = 2.2;
	/** Blocks from one swell in the snow to the next. */
	private static final int SWELL = 12;
	private static final int UNREACHED = 1000;
	/** How strongly it has to be spring for meltwater to stand on the ground. */
	private static final double SPRING = 0.3;
	private static final LongArrayFIFOQueue QUEUE = new LongArrayFIFOQueue();
	private static final LongOpenHashSet WAITING = new LongOpenHashSet();
	private static final Int2DoubleOpenHashMap SNOW = new Int2DoubleOpenHashMap();
	private static final Int2DoubleOpenHashMap FROST = new Int2DoubleOpenHashMap();
	private static double cachedYear = -1;
	/** Leaves changed between two looks at the clock. */
	private static final int LEAVES_AT_ONCE = 100;
	/** How far the chunk at the head of the queue is. */
	private static final Job LOADING = new Job();
	private static final int[] FLOOD = new int[256];
	private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();

	/** A chunk that is being brought up to date, possibly over several ticks. */
	static final class Job {
		private LevelChunk chunk;
		private boolean treesDone;
		private int column;
		private boolean wet;
		private double deepestFrost;
		private final int[] shore = new int[256];
		private final int[] heights = new int[256];

		void clear() {
			chunk = null;
		}

		private void start(LevelChunk next) {
			chunk = next;
			treesDone = false;
			column = 0;
			deepestFrost = 0;
			Arrays.fill(shore, -1);
		}
	}

	private CatchUp() {
	}

	static void clear() {
		QUEUE.clear();
		WAITING.clear();
		LOADING.clear();
		forgetCurves();
	}

	/** Settings changed, so the cached curves are out of date. */
	static void forgetCurves() {
		SNOW.clear();
		FROST.clear();
	}

	static void loaded(ServerLevel level, LevelChunk chunk) {
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}
		Tracked tracked = Tracked.of(chunk);
		long missed = SeasonView.SERVER.total - tracked.seen;
		if (tracked.seen < 0 || missed > MISSED) {
			long key = chunk.getPos().pack();
			if (Settings.CATCH_UP.on() && WAITING.add(key)) {
				QUEUE.enqueue(key);
			} else if (!Settings.CATCH_UP.on()) {
				tracked.seen = SeasonView.SERVER.total;
			}
		}
	}

	static boolean isWaiting(LevelChunk chunk) {
		return !WAITING.isEmpty() && WAITING.contains(chunk.getPos().pack());
	}

	public static int waiting() {
		return QUEUE.size();
	}

	static void tick(ServerLevel level) {
		if (QUEUE.isEmpty()) {
			return;
		}
		long start = System.nanoTime();
		while (!QUEUE.isEmpty() && Work.hasTime(start)) {
			long key = QUEUE.firstLong();
			LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
			if (chunk != null && !step(level, chunk, LOADING, Work.deadline(start, 1))) {
				break;
			}
			QUEUE.dequeueLong();
			WAITING.remove(key);
		}
		Work.book(Work.System.CATCH_UP, start);
	}

	/** Works on {@link #run} until the deadline, trees first. Returns true once the chunk is finished. */
	static boolean step(ServerLevel level, LevelChunk chunk, Job job, long deadline) {
		if (job.chunk != chunk) {
			job.start(chunk);
		}
		while (!job.treesDone) {
			job.treesDone = Canopy.pass(level, chunk, Tracked.of(chunk), LEAVES_AT_ONCE, true);
			if (System.nanoTime() - deadline >= 0) {
				return false;
			}
		}
		if (!ground(level, chunk, job, deadline)) {
			return false;
		}
		job.clear();
		return true;
	}

	/** Sets trees, snow, ice, leaf piles, puddles, grass and burned ground to what they should be today. */
	public static void run(ServerLevel level, LevelChunk chunk) {
		step(level, chunk, new Job(), System.nanoTime() + Long.MAX_VALUE / 2);
	}

	private static boolean ground(ServerLevel level, LevelChunk chunk, Job job, long deadline) {
		Tracked tracked = Tracked.of(chunk);
		SeasonView view = SeasonView.SERVER;
		long missed = tracked.seen < 0 ? Long.MAX_VALUE : view.total - tracked.seen;
		if (Math.abs(view.year - cachedYear) > 0.0005) {
			cachedYear = view.year;
			forgetCurves();
		}
		if (job.column == 0) {
			if (missed != Long.MAX_VALUE) {
				rest(level, chunk, tracked, missed);
			}
			job.wet = Mud.season() > SPRING && missed < Calendar.TICKS_PER_DAY * 4L;
		}
		double temperate = Settings.at(Settings.AIR_TEMPERATURE, view.year);
		int minX = chunk.getPos().getMinBlockX();
		int minZ = chunk.getPos().getMinBlockZ();
		while (job.column < 256) {
			if (job.column > 0 && System.nanoTime() - deadline >= 0) {
				return false;
			}
			int i = job.column++;
			int x = minX + (i & 15);
			int z = minZ + (i >> 4);
			int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
			job.heights[i] = top;
			if (top < level.getMinY()) {
				continue;
			}
			Holder<Biome> biome = Columns.biome(chunk, x, top + 1, z);
			double offset = Climate.airTemperature(view.year, biome, top + 1, level.getSeaLevel()) - temperate;
			Climate climate = Climate.behaviour(biome);
			int wanted = climate.canSnow() && biome.value().hasPrecipitation()
					? (int) Math.round(expectedSnow(offset) * unevenness(x, z)) : 0;
			int now = SnowCover.loose(chunk, x, z, Integer.MAX_VALUE);
			if (wanted > now) {
				SnowCover.add(level, chunk, x, z, wanted - now, false);
			} else if (wanted < now) {
				SnowCover.remove(level, chunk, x, z, now - wanted);
				if (wanted == 0 && job.wet && SnowCover.depth(chunk, x, z) == 0) {
					Puddles.melted(level, chunk, x, z);
				}
			}
			if (wanted == 0 && tracked.count(Tracked.SNOW) > 0) {
				int below = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				if (below < top) {
					SnowCover.removeBelow(level, chunk, x, below + 1, z, Integer.MAX_VALUE);
				}
			}
			AT.set(x, top, z);
			DryGrass.settle(level, chunk, AT, chunk.getBlockState(AT), climate);
			if (climate.canFreezeLakes() && !Climate.isSnowyAllYear(biome) && LakeIce.isPlainWater(chunk.getBlockState(AT.set(x, top, z)))) {
				job.shore[i] = UNREACHED;
				job.deepestFrost = Math.max(job.deepestFrost, frost(offset));
			}
		}
		if (frost(0) <= 0) {
			for (int key : tracked.map(Tracked.ICE).keySet().toIntArray()) {
				place(chunk, key);
				LakeIce.thaw(level, tracked, AT, 0);
			}
		}
		if (job.deepestFrost > 0 && Settings.ICE.on()) {
			freeze(level, chunk, job.shore, job.heights, job.deepestFrost);
		}
		tracked.seen = view.total;
		chunk.markUnsaved();
		return true;
	}

	private static void place(LevelChunk chunk, int key) {
		AT.set(chunk.getPos().getBlockX(key & 15), Tracked.keyY(key), chunk.getPos().getBlockZ(key >> 4 & 15));
	}

	/** Factor for the depth of one column. Even snow only swells gently from one place to the next. */
	private static double unevenness(int x, int z) {
		if (!Settings.SNOW_EVEN.on()) {
			return 0.75 + 0.5 * Foliage.random(x >> 1, 0, z >> 1);
		}
		int cellX = Math.floorDiv(x, SWELL);
		int cellZ = Math.floorDiv(z, SWELL);
		double inX = Curves.ramp(Math.floorMod(x, SWELL), 0, SWELL);
		double inZ = Curves.ramp(Math.floorMod(z, SWELL), 0, SWELL);
		double north = Curves.lerp(inX, Foliage.random(cellX, 0, cellZ), Foliage.random(cellX + 1, 0, cellZ));
		double south = Curves.lerp(inX, Foliage.random(cellX, 0, cellZ + 1), Foliage.random(cellX + 1, 0, cellZ + 1));
		return 0.85 + 0.3 * Curves.lerp(inZ, north, south);
	}

	private static double expectedSnow(double offset) {
		int step = (int) Math.round(offset * 2);
		if (!SNOW.containsKey(step)) {
			SNOW.put(step, SnowModel.expected(SeasonView.SERVER.year, step / 2.0));
		}
		return SNOW.get(step);
	}

	/** Days of frost in the current winter, less what has thawed since. */
	private static double frost(double offset) {
		int step = (int) Math.round(offset * 2);
		if (!FROST.containsKey(step)) {
			double days = 0;
			for (int i = STEPS - 1; i >= 0; i--) {
				double air = Settings.at(Settings.AIR_TEMPERATURE, Curves.wrap(SeasonView.SERVER.year - i / (double) STEPS)) + step / 2.0;
				days = air < Settings.ICE_FREEZE_BELOW.get() ? days + DAYS_PER_STEP : air > Math.max(Settings.ICE_THAW_ABOVE.get(), Settings.ICE_FREEZE_BELOW.get()) ? Math.max(0, days - DAYS_PER_STEP * 3) : days;
			}
			FROST.put(step, days);
		}
		return FROST.get(step);
	}

	/** Measures the distance to the shore inside this chunk and freezes what the frost has reached. */
	private static void freeze(ServerLevel level, LevelChunk chunk, int[] shore, int[] heights, double frost) {
		int head = 0;
		int tail = 0;
		for (int i = 0; i < 256; i++) {
			if (shore[i] == UNREACHED && touchesLand(level, chunk, heights[i], i)) {
				shore[i] = 1;
				FLOOD[tail++] = i;
			}
		}
		while (head < tail) {
			int i = FLOOD[head++];
			int x = i & 15;
			int z = i >> 4;
			for (int side = 0; side < 4; side++) {
				int nx = x + (side == 0 ? 1 : side == 1 ? -1 : 0);
				int nz = z + (side == 2 ? 1 : side == 3 ? -1 : 0);
				int next = nz << 4 | nx;
				if (nx >= 0 && nx < 16 && nz >= 0 && nz < 16 && shore[next] == UNREACHED && heights[next] == heights[i]) {
					shore[next] = shore[i] + 1;
					FLOOD[tail++] = next;
				}
			}
		}
		int reach = Settings.ICE_SHORE.whole();
		double speed = Settings.ICE_SPEED.get();
		for (int i = 0; i < 256; i++) {
			if (shore[i] <= 0 || shore[i] > reach) {
				continue;
			}
			double age = frost * speed - shore[i] / ICE_REACH;
			if (age > 0) {
				int stage = age > DEEP_AFTER ? 3 : age > LAKE_AFTER ? 2 : 1;
				AT.set(chunk.getPos().getBlockX(i & 15), heights[i], chunk.getPos().getBlockZ(i >> 4));
				int allowed = LakeIce.next(stage + 1, -1);
				LakeIce.freeze(level, chunk, AT, allowed > 0 ? allowed : LakeIce.next(0, 1), shore[i]);
			}
		}
	}

	private static boolean touchesLand(ServerLevel level, LevelChunk chunk, int y, int i) {
		int x = chunk.getPos().getBlockX(i & 15);
		int z = chunk.getPos().getBlockZ(i >> 4);
		for (int side = 0; side < 4; side++) {
			AT.set(x + (side == 0 ? 1 : side == 1 ? -1 : 0), y, z + (side == 2 ? 1 : side == 3 ? -1 : 0));
			LevelChunk next = level.getChunkSource().getChunkNow(AT.getX() >> 4, AT.getZ() >> 4);
			if (next != null) {
				BlockState state = next.getBlockState(AT);
				if (!state.isAir() && state.getFluidState().isEmpty() && LakeIce.stage(state) == 0) {
					return true;
				}
			}
		}
		return false;
	}

	/** Things that only fade: piles rot after winter, mud dries, burned ground heals. */
	private static void rest(ServerLevel level, LevelChunk chunk, Tracked tracked, long missed) {
		double stages = SeasonView.SERVER.stages();
		double days = missed / (double) Calendar.TICKS_PER_DAY;
		if (stages > 1 && stages < Settings.LEAF_TURN_FROM.get() || missed > 72L * Calendar.TICKS_PER_DAY) {
			for (int key : tracked.map(Tracked.PILE).keySet().toIntArray()) {
				place(chunk, key);
				BlockState state = chunk.getBlockState(AT);
				while (ModBlocks.isPile(state) && tracked.has(Tracked.PILE, AT)) {
					Piles.take(level, chunk, AT, state);
					state = chunk.getBlockState(AT);
				}
			}
		}
		if (days > 2 || Mud.season() < SPRING) {
			Mud.dry(level, chunk, tracked, 1);
			for (int key : tracked.map(Tracked.PUDDLE).keySet().toIntArray()) {
				place(chunk, key);
				Puddles.dry(level, chunk, tracked, AT);
			}
		}
		if (days > Settings.SCORCH_RECOVERY.get()) {
			for (int key : tracked.map(Tracked.SOIL).keySet().toIntArray()) {
				place(chunk, key);
				Plants.heal(level, chunk, AT);
			}
		}
	}
}
