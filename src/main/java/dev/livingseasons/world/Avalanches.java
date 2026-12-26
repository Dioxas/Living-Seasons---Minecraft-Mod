package dev.livingseasons.world;

import dev.livingseasons.registry.ModSounds;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;

/** Runs the slide queue on the real world and adds rumble, snow clouds and a push to large slides. */
public final class Avalanches {
	private static final int CALM_DOWN = 20;
	private static final int EFFECT_INTERVAL = 12;
	/** One in this many moves of an avalanche throws up a little snow. */
	private static final int DUST_EVERY = 24;
	private static final Slides SLIDES = new Slides();
	/** Layers that slid recently in each 16x16 area. */
	private static final Long2IntOpenHashMap RECENT = new Long2IntOpenHashMap();
	private static final BlockPos.MutableBlockPos CURSOR = new BlockPos.MutableBlockPos();
	private static long lastEffect;
	private static ServerLevel level;
	/** The slide logic mostly asks about columns in one chunk, so remember it. */
	private static LevelChunk chunk;

	private static final Slides.Grid WORLD = new Slides.Grid() {
		@Override
		public int height(int x, int z) {
			if (!load(x, z)) {
				return Slides.UNKNOWN;
			}
			return SnowCover.holdsMore(level, chunk, x, z) ? SnowCover.knownSurface(chunk, x, z) : Slides.UNKNOWN;
		}

		@Override
		public int loose(int x, int z, int enough) {
			return load(x, z) ? SnowCover.loose(chunk, x, z, enough) : 0;
		}

		@Override
		public int move(int fromX, int fromZ, int toX, int toZ, int amount) {
			int moved = load(toX, toZ) ? SnowCover.add(level, chunk, toX, toZ, amount, Settings.AVALANCHE_BURY.on()) : 0;
			if (moved > 0) {
				load(fromX, fromZ);
				SnowCover.remove(level, chunk, fromX, fromZ, moved);
			}
			return moved;
		}

		@Override
		public boolean firm(int x, int z) {
			return load(x, z) && chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15)
					== chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
		}
	};

	private Avalanches() {
	}

	private static boolean load(int x, int z) {
		if (chunk == null || chunk.getPos().x() != x >> 4 || chunk.getPos().z() != z >> 4) {
			chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
		}
		return chunk != null;
	}

	static void clear() {
		SLIDES.clear();
		RECENT.clear();
		chunk = null;
		level = null;
	}

	/** Snow grew here, so this column may have become too steep. */
	static void check(int x, int z) {
		if (Settings.AVALANCHES.on()) {
			SLIDES.check(x, z, Settings.QUEUE_LIMIT.whole());
		}
	}

	/** Something below this column changed, so its neighbours may have lost their hold as well. */
	static void checkAround(int x, int z) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				check(x + dx, z + dz);
			}
		}
	}

	public static int waiting() {
		return SLIDES.size();
	}

	static void tick(ServerLevel world) {
		if (SLIDES.isEmpty()) {
			return;
		}
		long start = System.nanoTime();
		if (!Settings.AVALANCHES.on()) {
			SLIDES.clear();
			return;
		}
		level = world;
		chunk = null;
		SnowCover.startTurn();
		int left = Settings.AVALANCHE_SPEED.whole();
		int difference = Settings.AVALANCHE_DIFFERENCE.whole();
		int minLoose = Settings.AVALANCHE_LOOSE.whole();
		int amount = Settings.AVALANCHE_AMOUNT.whole();
		int limit = Settings.QUEUE_LIMIT.whole();
		int radius = Settings.AVALANCHE_FLOW.on() ? Settings.AVALANCHE_RADIUS.whole() : 0;
		boolean slid = false;
		boolean flowed = SLIDES.isAvalanche();
		if (flowed) {
			SLIDES.advance(WORLD, limit);
			int keep = Settings.AVALANCHE_KEEP.whole();
			int slope = Settings.AVALANCHE_SLOPE.whole();
			// Every column moves at most once per tick, so the snow can be seen running down.
			for (int n = SLIDES.running(); n > 0 && left > 0 && Work.hasTime(start); n--) {
				if (SLIDES.flow(WORLD, keep, slope, limit)) {
					slid = true;
					if (left-- % DUST_EVERY == 0) {
						dust();
					}
				}
			}
		}
		while (left > 0 && SLIDES.hasSteps() && Work.hasTime(start)) {
			if (SLIDES.step(WORLD, difference, minLoose, amount, radius, limit)) {
				left--;
				slid = true;
				RECENT.addTo(BlockPos.asLong(SLIDES.toX >> 4, 0, SLIDES.toZ >> 4), SLIDES.moved);
			}
		}
		long time = level.getGameTime();
		if (slid && time - lastEffect >= EFFECT_INTERVAL
				&& (flowed || RECENT.get(BlockPos.asLong(SLIDES.toX >> 4, 0, SLIDES.toZ >> 4)) >= Settings.AVALANCHE_LARGE.whole())) {
			lastEffect = time;
			rumble();
		}
		if (time % CALM_DOWN == 0) {
			ObjectIterator<Long2IntMap.Entry> areas = RECENT.long2IntEntrySet().fastIterator();
			while (areas.hasNext()) {
				Long2IntMap.Entry area = areas.next();
				if (area.getIntValue() < 2) {
					areas.remove();
				} else {
					area.setValue(area.getIntValue() / 2);
				}
			}
		}
		chunk = null;
		Work.book(Work.System.AVALANCHES, start);
	}

	/** Lets as much snow fall on a column as it takes to bring it down. */
	public static void start(ServerLevel world, int x, int z) {
		LevelChunk target = world.getChunkSource().getChunkNow(x >> 4, z >> 4);
		if (target != null) {
			SnowCover.startTurn();
			SnowCover.add(world, target, x, z, Settings.AVALANCHE_LOOSE.whole() + Settings.AVALANCHE_AMOUNT.whole(), false);
			check(x, z);
		}
	}

	/** A snowball landed: a small chance of one more layer, which may be the one that is too much. */
	public static void snowball(ServerLevel world, HitResult hit) {
		if (world.dimension() != Level.OVERWORLD || !Settings.SNOWBALL_LAYER.on()
				|| world.getRandom().nextDouble() * 100 >= Settings.SNOWBALL_CHANCE.get()) {
			return;
		}
		int x = Mth.floor(hit.getLocation().x);
		int z = Mth.floor(hit.getLocation().z);
		LevelChunk target = world.getChunkSource().getChunkNow(x >> 4, z >> 4);
		if (target != null && Math.abs(SnowCover.surface(target, x, z, CURSOR) / 8.0 - hit.getLocation().y) < 2
				&& SnowCover.add(world, target, x, z, 1, false) > 0) {
			check(x, z);
		}
	}

	private static void dust() {
		int x = SLIDES.toX;
		int z = SLIDES.toZ;
		if (load(x, z)) {
			SnowCover.surface(chunk, x, z, CURSOR);
			level.sendParticles(ParticleTypes.CLOUD, x + 0.5, CURSOR.getY() + 0.8, z + 0.5, 3, 0.8, 0.4, 0.8, 0.03);
		}
	}

	private static void rumble() {
		int x = SLIDES.toX;
		int z = SLIDES.toZ;
		if (!load(x, z)) {
			return;
		}
		SnowCover.surface(chunk, x, z, CURSOR);
		double y = CURSOR.getY() + 0.5;
		level.playSound(null, x + 0.5, y, z + 0.5, ModSounds.AVALANCHE, SoundSource.WEATHER, 2.5F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		level.sendParticles(ParticleTypes.CLOUD, x + 0.5, y + 0.5, z + 0.5, 24, 3, 0.8, 3, 0.05);
		level.sendParticles(ParticleTypes.SNOWFLAKE, x + 0.5, y + 1, z + 0.5, 40, 4, 1.2, 4, 0.08);
		double push = Settings.AVALANCHE_PUSH.get();
		if (push <= 0) {
			return;
		}
		AABB area = new AABB(x - 6, y - 5, z - 6, x + 7, y + 4, z + 7);
		for (Entity entity : level.getEntities((Entity) null, area, e -> e instanceof LivingEntity && !e.isSpectator())) {
			entity.push((SLIDES.toX - SLIDES.fromX) * push, 0.02, (SLIDES.toZ - SLIDES.fromZ) * push);
			entity.syncVelocity = true;
		}
	}
}
