package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.season.Calendar;
import dev.livingseasons.season.Climate;
import dev.livingseasons.season.Curves;
import dev.livingseasons.season.Foliage;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.ints.Int2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Brings a chunk that was unloaded for long, or is new, to today's state in one step. Snow and ice come from the same
 * curves the live simulation follows, not from replaying the missed days. Players only get to see a chunk after that, so
 * they never watch it turn white.
 */
public final class CatchUp {
	/** Shorter absences are left to the live simulation. */
	private static final long MISSED = Calendar.TICKS_PER_DAY / 2;
	/** Absences shorter than this change too little to notice. */
	private static final long UNNOTICED = 600;
	/** The budget is stretched this much while players wait for chunks. */
	private static final double WAITING_BUDGET = 2.5;
	/** Blocks from one swell in the snow to the next. */
	private static final int SWELL = 12;
	/** Layers on a slope that has just come down, and how wide the areas are that came down together. */
	private static final int STEEP_LEAST = 3;
	private static final int SLOPE = 40;
	private static final int SLOPE_SEED = 91;
	/** How strongly it has to be spring for meltwater to stand on the ground. */
	private static final double SPRING = 0.3;
	private static final LongArrayList QUEUE = new LongArrayList();
	/** Completed once the chunk may be sent to players. */
	private static final Long2ObjectOpenHashMap<CompletableFuture<Void>> HELD = new Long2ObjectOpenHashMap<>();
	private static final LongOpenHashSet WAITING = new LongOpenHashSet();
	private static final Int2DoubleOpenHashMap SNOW = new Int2DoubleOpenHashMap();
	private static double cachedYear = -1;
	/** Leaves changed between two looks at the clock. */
	private static final int LEAVES_AT_ONCE = 100;
	/** How far the chunk at the head of the queue is. */
	private static final Job LOADING = new Job();
	private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();

	/** A chunk that is being brought up to date, possibly over several ticks. */
	static final class Job {
		private LevelChunk chunk;
		private boolean pilesDone;
		private boolean treesDone;
		/** Bare places whose leaves have landed again, or -1 if there is nothing to do. */
		private int shed;
		private int column;
		private boolean wet;
		/** Played as an ordinary turn, because little time has passed. */
		private boolean live;
		private long missed;
		private boolean surfaceDone;
		private final Columns.Turn turn = new Columns.Turn();

		void clear() {
			chunk = null;
		}

		private void start(LevelChunk next) {
			chunk = next;
			pilesDone = false;
			treesDone = false;
			shed = -1;
			column = 0;
			live = false;
			surfaceDone = false;
		}
	}

	private CatchUp() {
	}

	static void clear() {
		QUEUE.clear();
		WAITING.clear();
		LOADING.clear();
		ObjectArrayList<CompletableFuture<Void>> held = new ObjectArrayList<>(HELD.values());
		HELD.clear();
		held.forEach(future -> future.complete(null));
		forgetCurves();
	}

	/** Settings changed, so the cached curves are out of date. */
	static void forgetCurves() {
		SNOW.clear();
		LakeIce.forget();
	}

	static void loaded(ServerLevel level, LevelChunk chunk) {
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}
		// Short absences wait for hold(), because an ordinary turn needs the chunks around this one.
		if (isLong(Tracked.of(chunk))) {
			if (Settings.CATCH_UP.on()) {
				enqueue(chunk);
			} else {
				Tracked.of(chunk).seen = SeasonView.SERVER.total;
			}
		}
	}

	private static boolean isLong(Tracked tracked) {
		return tracked.seen < 0 || SeasonView.SERVER.total - tracked.seen > MISSED;
	}

	private static void enqueue(LevelChunk chunk) {
		Tracked tracked = Tracked.of(chunk);
		long key = chunk.getPos().pack();
		if ((tracked.jumped || tracked.seen < 0 || SeasonView.SERVER.total - tracked.seen > UNNOTICED) && WAITING.add(key)) {
			QUEUE.add(key);
		}
	}

	/**
	 * Asked when a chunk is about to be sent to the players around it.
	 *
	 * @return null if it shows today's state, otherwise a future that completes on the server thread once it does
	 */
	public static CompletableFuture<Void> hold(ServerLevel level, LevelChunk chunk) {
		if (level.dimension() != Level.OVERWORLD || !Settings.CATCH_UP.on()) {
			return null;
		}
		enqueue(chunk);
		return isWaiting(chunk) ? HELD.computeIfAbsent(chunk.getPos().pack(), key -> new CompletableFuture<>()) : null;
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
		long deadline = Work.deadline(start, HELD.isEmpty() ? 1 : WAITING_BUDGET);
		do {
			int at = next(level);
			long key = QUEUE.getLong(at);
			LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
			Tracked tracked = chunk == null ? null : Tracked.of(chunk);
			if (chunk != null && (LOADING.chunk == chunk && !LOADING.live || (tracked.jumped || isLong(tracked)
					? HELD.containsKey(key) || Surroundings.of(level, chunk).complete : hasNeighbours(level, chunk)))) {
				if (LOADING.chunk != chunk) {
					LOADING.start(chunk);
					if (!tracked.jumped && !isLong(tracked)) {
						LOADING.live = true;
						LOADING.missed = SeasonView.SERVER.total - tracked.seen;
						LOADING.turn.start(level, LOADING.missed);
						tracked.seen = SeasonView.SERVER.total;
					}
				}
				if (!(LOADING.live ? live(level, chunk, tracked, deadline) : step(level, chunk, LOADING, deadline))) {
					break;
				}
				tracked.jumped = false;
			}
			LOADING.clear();
			QUEUE.set(at, QUEUE.getLong(QUEUE.size() - 1));
			QUEUE.removeLong(QUEUE.size() - 1);
			WAITING.remove(key);
			// Without its surroundings a chunk is left alone here. It comes back when it is about to be sent.
			CompletableFuture<Void> held = HELD.remove(key);
			if (held != null) {
				held.complete(null);
			}
		} while (!QUEUE.isEmpty() && System.nanoTime() - deadline < 0);
		Work.book(Work.System.CATCH_UP, start);
	}

	/** Looking at a block in a chunk that is not there would load it at once and stop the server meanwhile. */
	private static boolean hasNeighbours(ServerLevel level, LevelChunk chunk) {
		for (int i = 0; i < 9; i++) {
			if (level.getChunkSource().getChunkNow(chunk.getPos().x() + i % 3 - 1, chunk.getPos().z() + i / 3 - 1) == null) {
				return false;
			}
		}
		return true;
	}

	/** Where in the queue the chunk is that was begun, or else the one nearest to a player. */
	private static int next(ServerLevel level) {
		if (LOADING.chunk != null) {
			int begun = QUEUE.indexOf(LOADING.chunk.getPos().pack());
			if (begun >= 0) {
				return begun;
			}
		}
		int best = 0;
		int nearest = Integer.MAX_VALUE;
		for (ServerPlayer player : level.players()) {
			int playerX = player.getBlockX() >> 4;
			int playerZ = player.getBlockZ() >> 4;
			for (int i = QUEUE.size() - 1; i >= 0; i--) {
				long key = QUEUE.getLong(i);
				int distance = Math.max(Math.abs(ChunkPos.getX(key) - playerX), Math.abs(ChunkPos.getZ(key) - playerZ));
				if (distance < nearest) {
					nearest = distance;
					best = i;
				}
			}
		}
		return best;
	}

	/** The ordinary turn a chunk missed while it was away for a short time. */
	private static boolean live(ServerLevel level, LevelChunk chunk, Tracked tracked, long deadline) {
		if (!LOADING.surfaceDone) {
			LOADING.surfaceDone = LOADING.turn.go(level, chunk, deadline);
			if (!LOADING.surfaceDone) {
				return false;
			}
		}
		while (!Canopy.pass(level, chunk, tracked, LEAVES_AT_ONCE, false)) {
			if (System.nanoTime() - deadline >= 0) {
				return false;
			}
		}
		Piles.tick(level, chunk, tracked, level.getRandom(), LOADING.missed);
		Mud.tick(level, chunk, tracked, LOADING.missed);
		return true;
	}

	/** Works on {@link #run} until the deadline, trees first. Returns true once the chunk is finished. */
	static boolean step(ServerLevel level, LevelChunk chunk, Job job, long deadline) {
		if (job.chunk != chunk) {
			job.start(chunk);
		}
		Tracked tracked = Tracked.of(chunk);
		if (!job.pilesDone) {
			job.pilesDone = true;
			oldLeaves(level, chunk, tracked, job);
		}
		while (!job.treesDone) {
			job.treesDone = Canopy.pass(level, chunk, tracked, LEAVES_AT_ONCE, true);
			if (System.nanoTime() - deadline >= 0) {
				return false;
			}
		}
		if (!ground(level, chunk, job, deadline)) {
			return false;
		}
		// Only now, because old snow is gone and the ground is free.
		while (job.shed >= 0) {
			job.shed = Canopy.shedAgain(level, chunk, tracked, job.shed, LEAVES_AT_ONCE);
			if (job.shed >= tracked.bare.size()) {
				job.shed = -1;
			}
			if (System.nanoTime() - deadline >= 0) {
				return false;
			}
		}
		tracked.autumn = Canopy.isAutumn(SeasonView.SERVER.stages());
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
		Surroundings around = Surroundings.of(level, chunk);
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
			if (top < level.getMinY()) {
				continue;
			}
			Holder<Biome> biome = Columns.biome(chunk, x, top + 1, z);
			double offset = around.air(i, view.year, top + 1, level.getSeaLevel()) - temperate;
			Climate climate = Climate.behaviour(biome);
			int wanted = climate.canSnow() && biome.value().hasPrecipitation()
					? (int) Math.round(expectedSnow(offset) * unevenness(x, z)) : 0;
			if (wanted > STEEP_LEAST && Settings.AVALANCHES.on() && isSteep(level, chunk, x, z)) {
				// More would have come down long ago, on some slopes only yesterday. If all were full, all would slide at once.
				double full = Foliage.patches(x, z, SLOPE, SLOPE_SEED);
				wanted = Math.min(wanted, (int) Curves.lerp(full, STEEP_LEAST, Math.max(STEEP_LEAST, Settings.AVALANCHE_LOOSE.whole() - 1)));
			}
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
			AT.set(x, top, z);
			BlockState ground = chunk.getBlockState(AT);
			LakeIce.settle(level, chunk, around, AT, ground);
		}
		for (int key : tracked.map(Tracked.ICE).keySet().toIntArray()) {
			place(chunk, key);
			LakeIce.settle(level, chunk, around, AT, chunk.getBlockState(AT));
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

	/** True if the ground beside this column is at least a block lower. */
	private static boolean isSteep(ServerLevel level, LevelChunk chunk, int x, int z) {
		int ground = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		for (int i = 0; i < 9; i++) {
			int nextX = x + i % 3 - 1;
			int nextZ = z + i / 3 - 1;
			LevelChunk next = nextX >> 4 == chunk.getPos().x() && nextZ >> 4 == chunk.getPos().z() ? chunk
					: level.getChunkSource().getChunkNow(nextX >> 4, nextZ >> 4);
			if (next != null && next.getHeight(Heightmap.Types.MOTION_BLOCKING, nextX, nextZ) < ground) {
				return true;
			}
		}
		return false;
	}

	/** Known for every half degree and evenly in between, so the snow line does not come in steps. */
	private static double expectedSnow(double offset) {
		int below = (int) Math.floor(offset * 2);
		return Curves.lerp(offset * 2 - below, snowAt(below), snowAt(below + 1));
	}

	private static double snowAt(int step) {
		if (!SNOW.containsKey(step)) {
			SNOW.put(step, SnowModel.expected(SeasonView.SERVER.year, step / 2.0));
		}
		return SNOW.get(step);
	}

	/** Clears the leaves of another year, before the trees drop those of this one. */
	private static void oldLeaves(ServerLevel level, LevelChunk chunk, Tracked tracked, Job job) {
		double stages = SeasonView.SERVER.stages();
		long missed = tracked.seen < 0 ? 0 : SeasonView.SERVER.total - tracked.seen;
		long year = 4L * SeasonView.SERVER.daysPerSeason * Calendar.TICKS_PER_DAY;
		boolean again = Canopy.isAutumn(stages) && (!tracked.autumn || missed > year / 2);
		if (!again && !(stages > 1 && stages < Settings.LEAF_TURN_FROM.get()) && missed <= year) {
			return;
		}
		for (int key : tracked.map(Tracked.PILE).keySet().toIntArray()) {
			place(chunk, key);
			BlockState state = chunk.getBlockState(AT);
			while (ModBlocks.isPile(state) && tracked.has(Tracked.PILE, AT)) {
				Piles.take(level, chunk, AT, state);
				state = chunk.getBlockState(AT);
			}
		}
		job.shed = again && Settings.LEAF_BARE.on() && !tracked.bare.isEmpty() ? 0 : -1;
	}

	/** Things that only fade: mud dries, burned ground heals. */
	private static void rest(ServerLevel level, LevelChunk chunk, Tracked tracked, long missed) {
		double days = missed / (double) Calendar.TICKS_PER_DAY;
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
