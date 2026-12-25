package dev.livingseasons.world;

import dev.livingseasons.season.Calendar;
import dev.livingseasons.season.Curves;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntIterator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Rain and meltwater turn low spots and the rims of puddles to vanilla mud in spring, and the sun dries them again.
 * Only mud whose original block is remembered dries, so mud from players or swamps stays.
 */
public final class Mud {
	/** Chance per day of rain for one low spot. */
	private static final double WET_PER_DAY = 2.5;
	private static final double DRY_PER_DAY = 1.2;
	private static final IntArrayList DUE = new IntArrayList();
	private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();

	private Mud() {
	}

	/** 1 in the middle of spring, 0 from early summer to winter. */
	static double season() {
		return Curves.window(SeasonView.SERVER.year, -0.5, 0.5, 2.5, 3.3);
	}

	static void rain(ServerLevel level, LevelChunk chunk, BlockPos ground, BlockState state, double days, RandomSource random) {
		if (random.nextDouble() < WET_PER_DAY * season() * Settings.MUD_SPREAD.get() * days) {
			wet(level, chunk, ground, state);
		}
	}

	/** Makes this block muddy if it lies lower than its surroundings. */
	static void wet(ServerLevel level, LevelChunk chunk, BlockPos ground, BlockState state) {
		if (state.is(Tags.GETS_MUDDY) && isLow(level, ground)) {
			make(level, chunk, ground, state);
		}
	}

	static void make(ServerLevel level, LevelChunk chunk, BlockPos ground, BlockState state) {
		if (Settings.MUD.on() && state.is(Tags.GETS_MUDDY)) {
			Tracked.of(chunk).setOriginal(ground, snowy(state, false));
			Edits.set(level, ground, Blocks.MUD.defaultBlockState());
			chunk.markUnsaved();
		}
	}

	private static BlockState snowy(BlockState state, boolean snowy) {
		return state.hasProperty(BlockStateProperties.SNOWY) ? state.setValue(BlockStateProperties.SNOWY, snowy) : state;
	}

	private static boolean isLow(ServerLevel level, BlockPos pos) {
		int higher = 0;
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			int x = pos.getX() + direction.getStepX() * 2;
			int z = pos.getZ() + direction.getStepZ() * 2;
			LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
			if (chunk == null) {
				return false;
			}
			int height = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
			if (height < pos.getY()) {
				return false;
			}
			if (height > pos.getY()) {
				higher++;
			}
		}
		return higher > 0;
	}

	/** Lets the mud of one chunk dry for the given number of ticks. */
	static void tick(ServerLevel level, LevelChunk chunk, Tracked tracked, long ticks) {
		if (tracked.originals().isEmpty()) {
			return;
		}
		double days = ticks / (double) Calendar.TICKS_PER_DAY * SnowModel.yearScale();
		dry(level, chunk, tracked, Settings.MUD.on() ? DRY_PER_DAY * Settings.MUD_DRYING.get() * (1.2 - season()) * days : 1);
	}

	/** Dries every block of our mud with the given chance. */
	static void dry(ServerLevel level, LevelChunk chunk, Tracked tracked, double chance) {
		RandomSource random = level.getRandom();
		DUE.clear();
		for (IntIterator keys = tracked.originals().keySet().iterator(); keys.hasNext();) {
			int key = keys.nextInt();
			if (chunk.getBlockState(place(chunk, key)).is(Blocks.MUD) && random.nextDouble() < chance) {
				DUE.add(key);
			}
		}
		for (int i = 0; i < DUE.size(); i++) {
			place(chunk, DUE.getInt(i));
			if (chance >= 1 || !level.isRainingAt(AT.move(Direction.UP))) {
				restore(level, chunk, place(chunk, DUE.getInt(i)));
			}
		}
	}

	private static BlockPos place(LevelChunk chunk, int key) {
		return AT.set(chunk.getPos().getBlockX(key & 15), Tracked.keyY(key), chunk.getPos().getBlockZ(key >> 4 & 15));
	}

	static void restore(ServerLevel level, LevelChunk chunk, BlockPos pos) {
		BlockState original = Tracked.of(chunk).takeOriginal(pos);
		boolean covered = SnowCover.layers(chunk.getBlockState(pos.above())) > 0;
		Edits.set(level, pos, original == null ? Blocks.DIRT.defaultBlockState() : snowy(original, covered));
		chunk.markUnsaved();
	}
}
