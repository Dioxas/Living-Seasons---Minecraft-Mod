package dev.livingseasons.client.render;

import java.util.function.Predicate;

import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Redraws leaves and grass when the season has moved on by one visible step. Only sections that contain them are
 * rebuilt, nearest first and a few per frame, so the change never causes a stutter.
 */
public final class Meshes {
	private static final Predicate<BlockState> SEASONAL = state -> state.getBlock() instanceof LeavesBlock || state.is(Blocks.GRASS_BLOCK)
			|| state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.SUGAR_CANE);
	/** Columns without anything to redraw are cheap to skip, but not free. */
	private static final int SKIPS_PER_FRAME = 64;
	/** Sections per second for each section per frame, so that high frame rates do not mean more work. */
	private static final double FRAMES = 60;
	/** Shortest time between the starts of two passes, for servers that run faster than 20 ticks per second. */
	private static final long PAUSE = 5_000_000_000L;
	/** A change of date this large, in stages, was made by hand and shows at once. */
	private static final double JUMP = 0.3;

	private static final LongOpenHashSet LOADED = new LongOpenHashSet();
	/** Columns still to do, farthest first, so the next one is taken from the end. */
	private static final LongArrayList QUEUE = new LongArrayList();
	private static long signature;
	private static boolean fresh = true;
	private static int section;
	private static double allowance;
	private static long lastFrame;
	private static long lastPass;

	private Meshes() {
	}

	public static void register() {
		ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> LOADED.add(ChunkPos.pack(chunk.getPos().x(), chunk.getPos().z())));
		ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> LOADED.remove(ChunkPos.pack(chunk.getPos().x(), chunk.getPos().z())));
	}

	/** Called when the player enters a world or changes dimension. */
	public static void changeLevel(ClientLevel level) {
		LOADED.removeIf(pos -> level.getChunkSource().getChunk(ChunkPos.getX(pos), ChunkPos.getZ(pos), ChunkStatus.FULL, false) == null);
		QUEUE.clear();
		fresh = true;
	}

	/** Once per client tick: starts a pass if something should look different by now. */
	public static void tick(Minecraft client, ClientLevel level) {
		if (!QUEUE.isEmpty() || !fresh && level.getGameTime() % 10 != 0) {
			return;
		}
		double today = SeasonView.CLIENT.stages();
		long wanted = LeafState.signature(today);
		long now = System.nanoTime();
		if (!fresh && (wanted == signature || now - lastPass < PAUSE && Math.abs(today - LeafState.stages) < JUMP)) {
			return;
		}
		lastPass = now;
		signature = wanted;
		fresh = false;
		GrassTint.learn(level);
		LeafState.take(level);
		level.clearTintCaches();
		int x = client.player.chunkPosition().x();
		int z = client.player.chunkPosition().z();
		QUEUE.addAll(LOADED);
		QUEUE.sort((a, b) -> Long.compare(distance(b, x, z), distance(a, x, z)));
		section = 0;
	}

	/** The next pass starts with the next tick, for example after a setting was changed. */
	public static void refresh() {
		fresh = true;
	}

	private static long distance(long pos, int x, int z) {
		long dx = ChunkPos.getX(pos) - x;
		long dz = ChunkPos.getZ(pos) - z;
		return dx * dx + dz * dz;
	}

	/** Once per frame: hands a few sections to the chunk builder. */
	public static void frame(Minecraft client) {
		ClientLevel level = client.level;
		if (QUEUE.isEmpty() || level == null) {
			return;
		}
		long now = System.nanoTime();
		int most = Settings.CHUNKS_PER_FRAME.whole();
		allowance = Math.min(most, allowance + (now - lastFrame) / 1e9 * FRAMES * most);
		lastFrame = now;
		int left = (int) allowance;
		allowance -= left;
		for (int skips = 0; left > 0 && skips < SKIPS_PER_FRAME && !QUEUE.isEmpty(); skips++) {
			long pos = QUEUE.getLong(QUEUE.size() - 1);
			LevelChunk chunk = level.getChunkSource().getChunk(ChunkPos.getX(pos), ChunkPos.getZ(pos), ChunkStatus.FULL, false);
			if (chunk != null) {
				LevelChunkSection[] sections = chunk.getSections();
				while (section < sections.length && left > 0) {
					if (!sections[section].hasOnlyAir() && sections[section].maybeHas(SEASONAL)) {
						client.levelExtractor.setSectionDirty(ChunkPos.getX(pos), level.getSectionYFromSectionIndex(section), ChunkPos.getZ(pos));
						left--;
					}
					section++;
				}
				if (section < sections.length) {
					return;
				}
			}
			section = 0;
			QUEUE.removeLong(QUEUE.size() - 1);
		}
	}

	/** True while a pass is running. */
	public static boolean isBusy() {
		return !QUEUE.isEmpty();
	}
}