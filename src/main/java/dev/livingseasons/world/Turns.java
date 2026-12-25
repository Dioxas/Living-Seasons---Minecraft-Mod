package dev.livingseasons.world;

import dev.livingseasons.season.Calendar;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Gives every loaded chunk a turn now and then, in which everything that changed there since its last turn happens at
 * once. A client has to redraw a chunk section after any change inside it, no matter how many blocks changed, so a few
 * chunks with many changes cost far less than many chunks with one change each. Chunks near a player get turns more
 * often, and the number of turns per real second is limited, so a high tick rate can never flood the client.
 */
public final class Turns {
	/** Distances to the nearest player in chunks, and the ticks between two turns up to there. */
	private static final int[] DISTANCES = {1, 3, 6, 10};
	private static final int[] INTERVALS = {100, 200, 500, 900};
	/** Even far away less than one layer falls between two turns, so no chunk turns white at once. */
	private static final int FAR_INTERVAL = 1800;
	/** After a jump of the calendar this long, a chunk is set to today's state instead of being simulated. */
	private static final long JUMP = 3L * Calendar.TICKS_PER_DAY;
	private static final int MOST_PER_TICK = 4;
	/** Ticks between two searches through all chunks. */
	private static final int SEARCH_EVERY = 10;
	/** A chunk whose own data has changed this long is saved, even if no block changed. */
	private static final int SAVE_AFTER = 6000;
	private static final double NOT_DUE = -1;

	private static final class Entry {
		final LevelChunk chunk;
		final Tracked tracked;
		int index;
		double urgency;
		boolean gone;

		Entry(LevelChunk chunk, Tracked tracked) {
			this.chunk = chunk;
			this.tracked = tracked;
		}
	}

	private static final Long2ObjectOpenHashMap<Entry> BY_POSITION = new Long2ObjectOpenHashMap<>();
	private static final ObjectArrayList<Entry> ALL = new ObjectArrayList<>();
	/** The budget is stretched this much while chunks change to another date, which only a command can cause. */
	private static final double JUMP_BUDGET = 2;
	private static final CatchUp.Job JOB = new CatchUp.Job();
	private static final Columns.Turn TURN = new Columns.Turn();
	/** Ticks the current turn makes up for. */
	private static long missed;
	private static boolean columnsDone;
	private static final int LEAVES_AT_ONCE = 100;
	/** A chunk whose turn is not over yet. It goes on before any other starts. */
	private static Entry unfinished;
	private static double allowance;
	/** The most urgent chunks at the last search, in order. */
	private static final Entry[] DUE = new Entry[MOST_PER_TICK * SEARCH_EVERY];
	private static int due;
	private static int nextDue;
	private static int untilSearch;
	private static long lastTime;
	private static int[] playerX = new int[4];
	private static int[] playerZ = new int[4];
	private static int players;
	/** Turns since the game started. */
	static int done;

	private Turns() {
	}

	static void clear() {
		BY_POSITION.clear();
		ALL.clear();
		JOB.clear();
		unfinished = null;
		forgetSearch();
		allowance = 0;
		lastTime = 0;
	}

	static void loaded(ServerLevel level, LevelChunk chunk) {
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}
		unloaded(level, chunk);
		Entry entry = new Entry(chunk, Tracked.of(chunk));
		entry.index = ALL.size();
		ALL.add(entry);
		BY_POSITION.put(chunk.getPos().pack(), entry);
	}

	static void unloaded(ServerLevel level, LevelChunk chunk) {
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}
		Entry entry = BY_POSITION.remove(chunk.getPos().pack());
		if (entry != null) {
			entry.gone = true;
			if (entry == unfinished) {
				unfinished = null;
				JOB.clear();
			}
			Entry last = ALL.pop();
			if (last != entry) {
				ALL.set(entry.index, last);
				last.index = entry.index;
			}
		}
	}

	/** The date was changed by hand: every loaded chunk is set to the new date, the nearest ones first. */
	public static void dateChanged() {
		if (Settings.CATCH_UP.on()) {
			for (Entry entry : ALL) {
				entry.tracked.jumped = true;
			}
			forgetSearch();
		}
	}

	/** Chunks that still show an older date. */
	public static int waiting() {
		int count = 0;
		for (Entry entry : ALL) {
			count += entry.tracked.jumped && isActive(entry) ? 1 : 0;
		}
		return count;
	}

	static void tick(ServerLevel level) {
		long now = System.nanoTime();
		untilSearch--;
		double perSecond = Settings.CHUNKS_PER_SECOND.get();
		if (lastTime != 0) {
			allowance = Math.min(Math.max(1, perSecond / 5), allowance + (now - lastTime) / 1e9 * perSecond);
		}
		lastTime = now;
		if (unfinished != null) {
			if (unfinished.tracked.jumped) {
				set(level, unfinished, Work.deadline(now, JUMP_BUDGET));
			} else {
				live(level, unfinished, Work.deadline(now, 1));
			}
		}
		if (unfinished != null || allowance < 1 || ALL.isEmpty()) {
			Work.book(Work.System.COLUMNS, now);
			return;
		}
		findPlayers(level);
		for (int i = 0; i < MOST_PER_TICK && allowance >= 1 && unfinished == null; i++) {
			Entry next = mostUrgent();
			if (next == null || i > 0 && !Work.hasTime(now)) {
				break;
			}
			allowance--;
			done++;
			run(level, next, now);
		}
		Work.book(Work.System.COLUMNS, now);
	}

	private static void findPlayers(ServerLevel level) {
		players = 0;
		for (ServerPlayer player : level.players()) {
			if (players == playerX.length) {
				playerX = java.util.Arrays.copyOf(playerX, players * 2);
				playerZ = java.util.Arrays.copyOf(playerZ, players * 2);
			}
			playerX[players] = player.getBlockX() >> 4;
			playerZ[players++] = player.getBlockZ() >> 4;
		}
	}

	/** The next chunk whose turn it is, or null. All chunks are only searched now and then, and the most urgent ones queued. */
	private static Entry mostUrgent() {
		while (true) {
			while (nextDue < due) {
				Entry entry = DUE[nextDue++];
				if (!entry.gone && isActive(entry) && !CatchUp.isWaiting(entry.chunk)) {
					return entry;
				}
			}
			if (untilSearch > 0) {
				return null;
			}
			untilSearch = SEARCH_EVERY;
			search();
		}
	}

	private static void search() {
		due = 0;
		nextDue = 0;
		long total = SeasonView.SERVER.total;
		double speed = Settings.COLUMN_SAMPLES.get();
		// By index, because an iterator would be garbage.
		for (int i = ALL.size() - 1; i >= 0; i--) {
			Entry entry = ALL.get(i);
			double urgency = urgency(entry, total, speed);
			if (urgency < 1 || due == DUE.length && urgency <= DUE[due - 1].urgency || !isActive(entry) || CatchUp.isWaiting(entry.chunk)) {
				continue;
			}
			entry.urgency = urgency;
			int at = due < DUE.length ? due++ : due - 1;
			while (at > 0 && DUE[at - 1].urgency < urgency) {
				DUE[at] = DUE[at - 1];
				at--;
			}
			DUE[at] = entry;
		}
	}

	private static void forgetSearch() {
		due = 0;
		nextDue = 0;
		untilSearch = 0;
		java.util.Arrays.fill(DUE, null);
	}

	/** Clients only hear about changes in active chunks. Those at the rim of the loaded area wait until they are. */
	private static boolean isActive(Entry entry) {
		return entry.chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING);
	}

	private static double urgency(Entry entry, long total, double speed) {
		Tracked tracked = entry.tracked;
		if (!tracked.jumped && total - tracked.seen < INTERVALS[0] / speed) {
			return NOT_DUE;
		}
		int distance = Integer.MAX_VALUE;
		for (int i = 0; i < players; i++) {
			distance = Math.min(distance, Math.max(Math.abs(entry.chunk.getPos().x() - playerX[i]), Math.abs(entry.chunk.getPos().z() - playerZ[i])));
		}
		if (tracked.jumped) {
			return 1e12 - Math.min(distance, 1000);
		}
		int interval = FAR_INTERVAL;
		for (int i = DISTANCES.length - 1; i >= 0 && distance <= DISTANCES[i]; i--) {
			interval = INTERVALS[i];
		}
		return (total - tracked.seen) * speed / interval;
	}

	/** Sets a chunk to today's date, as far as the time allows. It stays marked until it is finished. */
	private static void set(ServerLevel level, Entry entry, long deadline) {
		entry.tracked.jumped = !CatchUp.step(level, entry.chunk, JOB, deadline);
		unfinished = entry.tracked.jumped ? entry : null;
	}

	/** Goes on with an ordinary turn: the surface first, then trees, piles and mud. */
	private static void live(ServerLevel level, Entry entry, long deadline) {
		LevelChunk chunk = entry.chunk;
		Tracked tracked = entry.tracked;
		unfinished = entry;
		if (!columnsDone) {
			columnsDone = TURN.go(level, chunk, deadline);
			if (!columnsDone) {
				return;
			}
		}
		while (!Canopy.pass(level, chunk, tracked, LEAVES_AT_ONCE, false)) {
			if (System.nanoTime() - deadline >= 0) {
				return;
			}
		}
		unfinished = null;
		Piles.tick(level, chunk, tracked, level.getRandom(), missed);
		Mud.tick(level, chunk, tracked, missed);
	}

	/** Everything that happened in this chunk since its last turn. */
	private static void run(ServerLevel level, Entry entry, long start) {
		LevelChunk chunk = entry.chunk;
		Tracked tracked = entry.tracked;
		long total = SeasonView.SERVER.total;
		missed = tracked.seen < 0 ? 0 : total - tracked.seen;
		if (tracked.jumped || missed > JUMP && Settings.CATCH_UP.on()) {
			tracked.jumped = true;
			set(level, entry, Work.deadline(start, JUMP_BUDGET));
			return;
		}
		tracked.seen = total;
		if (missed > 0) {
			TURN.start(level, missed);
			columnsDone = false;
			live(level, entry, Work.deadline(start, 1));
		}
		if (total - tracked.saved > SAVE_AFTER) {
			tracked.saved = total;
			chunk.markUnsaved();
		}
	}
}