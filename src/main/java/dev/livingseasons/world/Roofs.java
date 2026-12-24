package dev.livingseasons.world;

import dev.livingseasons.block.RoofIcicleBlock;
import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.registry.ModSounds;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Snow load on roofs, and the icicles below their edges. */
public final class Roofs {
	private static final int TICKS_PER_SECOND = 20;
	private static final int CREAK_INTERVAL = 40;
	private static final int DEEPEST_WALL = 64;
	private static final int MAX_FALL_DAMAGE = 40;
	private static final double ICICLES_PER_DAY = 0.5;
	private static final double ICICLE_DROPS_PER_DAY = 0.25;
	/** Roof block and the game time when it gives way. */
	private static final Long2LongOpenHashMap WARNED = new Long2LongOpenHashMap();
	private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos NEXT = new BlockPos.MutableBlockPos();
	private static final LongArrayFIFOQueue QUEUE = new LongArrayFIFOQueue();
	private static final LongOpenHashSet SEEN = new LongOpenHashSet();

	private Roofs() {
	}

	static void clear() {
		WARNED.clear();
	}

	static boolean isRoof(BlockState state) {
		return material(state) != null;
	}

	private static Setting material(BlockState state) {
		if (state.is(Tags.ROOF_STONE)) {
			return Settings.ROOF_STONE;
		}
		if (state.is(Tags.ROOF_WOOD)) {
			return Settings.ROOF_WOOD;
		}
		if (state.is(Tags.ROOF_GLASS)) {
			return Settings.ROOF_GLASS;
		}
		return state.is(Tags.ROOF_OTHER) ? Settings.ROOF_OTHER : null;
	}

	/** One visit to a column with a building material on top. Starts the warning if the roof is overloaded. */
	public static void checkLoad(ServerLevel level, LevelChunk chunk, int x, int z) {
		if (!Settings.ROOFS.on()) {
			return;
		}
		int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
		AT.set(x, y, z);
		if (!WARNED.containsKey(AT.asLong()) && isOverloaded(level, chunk, AT)) {
			WARNED.put(AT.asLong(), level.getGameTime() + Settings.ROOF_WARNING.whole() * (long) TICKS_PER_SECOND);
		}
	}

	private static boolean isOverloaded(ServerLevel level, LevelChunk chunk, BlockPos roof) {
		BlockState state = chunk.getBlockState(roof);
		Setting material = material(state);
		if (material == null || SnowCover.depth(chunk, roof.getX(), roof.getZ()) < Settings.ROOF_LAYERS.whole() * material.get()) {
			return false;
		}
		NEXT.setWithOffset(roof, Direction.DOWN);
		return !chunk.getBlockState(NEXT).is(BlockTags.BLOCKS_MOTION) && !isSupported(level, roof, Settings.ROOF_DISTANCE.whole());
	}

	/** Walks along the roof, block by block, looking for a wall or pillar closer than the given distance. */
	private static boolean isSupported(ServerLevel level, BlockPos roof, int distance) {
		QUEUE.clear();
		SEEN.clear();
		QUEUE.enqueue(roof.asLong());
		SEEN.add(roof.asLong());
		int left = 1;
		int steps = 0;
		while (!QUEUE.isEmpty() && steps < distance) {
			long at = QUEUE.dequeueLong();
			int x = BlockPos.getX(at);
			int y = BlockPos.getY(at);
			int z = BlockPos.getZ(at);
			if (standsOnGround(level, x, y, z)) {
				return true;
			}
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				// Sloped roofs go up or down one block at a time.
				for (int dy = -1; dy <= 1; dy++) {
					NEXT.set(x + direction.getStepX(), y + dy, z + direction.getStepZ());
					if (!SEEN.contains(NEXT.asLong()) && level.getBlockState(NEXT).is(BlockTags.BLOCKS_MOTION)) {
						SEEN.add(NEXT.asLong());
						QUEUE.enqueue(NEXT.asLong());
					}
				}
			}
			if (--left == 0) {
				left = QUEUE.size();
				steps++;
			}
		}
		return false;
	}

	/** True if there is nothing but solid blocks below, down to something that is not a building material. */
	private static boolean standsOnGround(ServerLevel level, int x, int y, int z) {
		for (int dy = 1; dy <= DEEPEST_WALL; dy++) {
			BlockState below = level.getBlockState(NEXT.set(x, y - dy, z));
			if (!below.is(BlockTags.BLOCKS_MOTION)) {
				return false;
			}
			if (!isRoof(below) && !below.is(BlockTags.LOGS)) {
				return true;
			}
		}
		return true;
	}

	static void tick(ServerLevel level) {
		if (WARNED.isEmpty()) {
			return;
		}
		long start = System.nanoTime();
		long time = level.getGameTime();
		List<BlockPos> falling = null;
		var iterator = WARNED.long2LongEntrySet().fastIterator();
		while (iterator.hasNext()) {
			Long2LongMap.Entry entry = iterator.next();
			AT.set(entry.getLongKey());
			LevelChunk chunk = level.getChunkSource().getChunkNow(AT.getX() >> 4, AT.getZ() >> 4);
			if (chunk == null || !Settings.ROOFS.on()) {
				iterator.remove();
				continue;
			}
			if (time >= entry.getLongValue()) {
				BlockPos roof = AT.immutable();
				iterator.remove();
				if (isOverloaded(level, chunk, roof)) {
					falling = falling == null ? new ArrayList<>() : falling;
					falling.add(roof);
				}
			} else if ((time + AT.getX() * 7L + AT.getZ() * 13L) % CREAK_INTERVAL == 0) {
				warn(level, chunk.getBlockState(AT));
			}
		}
		if (falling != null) {
			falling.forEach(roof -> collapse(level, roof));
		}
		Work.book(Work.System.ROOFS, start);
	}

	private static void warn(ServerLevel level, BlockState state) {
		RandomSource random = level.getRandom();
		level.playSound(null, AT, ModSounds.ROOF_CREAK, SoundSource.BLOCKS, 1, 0.6F + random.nextFloat() * 0.3F);
		level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, state), AT.getX() + 0.5, AT.getY() - 0.1, AT.getZ() + 0.5, 5, 0.4, 0, 0.4, 0);
	}

	private static void collapse(ServerLevel level, BlockPos roof) {
		LevelChunk chunk = level.getChunkAt(roof);
		int layers = SnowCover.remove(level, chunk, roof.getX(), roof.getZ(), Integer.MAX_VALUE);
		BlockState state = level.getBlockState(roof);
		if (state.hasBlockEntity()) {
			level.destroyBlock(roof, true);
		} else {
			FallingBlockEntity block = FallingBlockEntity.fall(level, roof, state);
			if (Settings.ROOF_DAMAGE.get() > 0) {
				block.setHurtsEntities((float) Settings.ROOF_DAMAGE.get(), MAX_FALL_DAMAGE);
			}
		}
		// The snow lands on the floor below.
		SnowCover.add(level, chunk, roof.getX(), roof.getZ(), layers, false);
		level.playSound(null, roof, ModSounds.ROOF_COLLAPSE, SoundSource.BLOCKS, 1.2F, 0.8F);
		level.sendParticles(ParticleTypes.CLOUD, roof.getX() + 0.5, roof.getY(), roof.getZ() + 0.5, 8, 0.4, 0.3, 0.4, 0.02);
		Avalanches.checkAround(roof.getX(), roof.getZ());
	}

	/** One visit to a roof column: icicles grow in frost, and fall in the thaw or now and then on their own. */
	static void icicles(ServerLevel level, LevelChunk chunk, int x, int top, int z, double air, double days, RandomSource random) {
		AT.set(x, top - 1, z);
		BlockState below = chunk.getBlockState(AT);
		if (below.is(ModBlocks.ROOF_ICICLE)) {
			boolean thaw = air > 1 || !Settings.ICICLES.on();
			if (thaw && random.nextDouble() < 12 * days || !thaw && random.nextDouble() < ICICLE_DROPS_PER_DAY * days) {
				drop(level, AT);
			} else if (!thaw && random.nextDouble() < ICICLES_PER_DAY * Settings.ICICLE_SPEED.get() * days) {
				grow(level, chunk, x, top - 1, z);
			}
			return;
		}
		if (Settings.ICICLES.on() && air < 0 && below.isAir() && random.nextDouble() < ICICLES_PER_DAY * Settings.ICICLE_SPEED.get() * days
				&& chunk.getBlockState(NEXT.set(x, top - 3, z)).isAir() && isEdge(level, x, top, z)
				&& ModBlocks.ROOF_ICICLE.defaultBlockState().canSurvive(level, AT)) {
			Edits.set(level, AT, ModBlocks.ROOF_ICICLE.defaultBlockState());
		}
	}

	static void drop(ServerLevel level, BlockPos top) {
		if (Settings.ICICLE_FALLING.on()) {
			RoofIcicleBlock.drop(level, top, (float) Settings.ICICLE_DAMAGE.get());
		} else {
			BlockPos.MutableBlockPos pos = top.mutable();
			while (level.getBlockState(pos).is(ModBlocks.ROOF_ICICLE)) {
				Edits.set(level, pos, Blocks.AIR.defaultBlockState());
				pos.move(Direction.DOWN);
			}
		}
	}

	private static void grow(ServerLevel level, LevelChunk chunk, int x, int top, int z) {
		int length = chunk.getBlockState(NEXT.set(x, top, z)).getValue(RoofIcicleBlock.PART) + 1;
		if (length >= Settings.ICICLE_LENGTH.whole() || !chunk.getBlockState(NEXT.set(x, top - length, z)).isAir()
				|| !chunk.getBlockState(NEXT.set(x, top - length - 1, z)).isAir()) {
			return;
		}
		for (int i = 0; i <= length; i++) {
			Edits.set(level, NEXT.set(x, top - i, z), ModBlocks.ROOF_ICICLE.defaultBlockState().setValue(RoofIcicleBlock.PART, length - i));
		}
	}

	private static boolean isEdge(ServerLevel level, int x, int top, int z) {
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			int nx = x + direction.getStepX();
			int nz = z + direction.getStepZ();
			LevelChunk chunk = level.getChunkSource().getChunkNow(nx >> 4, nz >> 4);
			if (chunk != null && chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, nx & 15, nz & 15) < top - 1) {
				return true;
			}
		}
		return false;
	}
}
