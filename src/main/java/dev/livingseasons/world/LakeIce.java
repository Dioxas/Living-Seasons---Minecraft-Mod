package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.season.Climate;
import dev.livingseasons.season.Curves;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.ints.Int2DoubleOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Freezes open water from the shore towards the centre and thaws it again. How thick the ice is at one place follows
 * from the days of frost so far and the distance to the shore, never from the chunk, so all chunks agree on its edge.
 */
final class LakeIce {
	/** Blocks the ice moves away from the shore per day of frost. */
	private static final double REACH = 10;
	/** Days of frost after the first ice at a place until it has each stage. */
	private static final double[] AFTER = {0, 0, 1, 2.2};
	/** Ice thaws this many times faster than it grows. */
	private static final double THAW_FACTOR = 3;
	/** Next to open water that never freezes the ice gets thinner by one of these days per this part of a block. */
	private static final double EDGE = 0.5;
	/** Days of frost that are missing where all around has a climate without ice. */
	private static final double MILD = 10;
	/** A stage that is due for less than this many days comes at once. */
	private static final double RECENT = 0.3;
	/** Chances per day of a 72-day year that a hole closes, ice catches up in thickness, or thaws late. */
	private static final double CLOSE = 12;
	private static final double THICKEN = 1.2;
	private static final double THAW = 3;
	private static final int STEPS = 1440;
	private static final double DAYS_PER_STEP = 72.0 / STEPS;
	/** Days of frost so far for a climate at a height, valid for one moment of the year. */
	private static final Int2DoubleOpenHashMap FROST = new Int2DoubleOpenHashMap();
	private static double frostYear = -1;

	private LakeIce() {
	}

	/** Settings changed, so the days of frost have to be counted again. */
	static void forget() {
		FROST.clear();
	}

	private static boolean anyStage() {
		return Settings.ICE_THIN.on() || Settings.ICE_LAKE.on() || Settings.ICE_DEEP.on();
	}

	static int stage(BlockState state) {
		return state.is(ModBlocks.THIN_ICE) ? 1 : state.is(ModBlocks.LAKE_ICE) ? 2 : state.is(Blocks.ICE) ? 3 : 0;
	}

	static BlockState state(int stage) {
		return switch (stage) {
			case 1 -> ModBlocks.THIN_ICE.defaultBlockState();
			case 2 -> ModBlocks.LAKE_ICE.defaultBlockState();
			case 3 -> Blocks.ICE.defaultBlockState();
			default -> Blocks.WATER.defaultBlockState();
		};
	}

	private static boolean isOn(int stage) {
		return stage == 0 || (stage == 1 ? Settings.ICE_THIN : stage == 2 ? Settings.ICE_LAKE : Settings.ICE_DEEP).on();
	}

	/** The next stage in the given direction that is switched on, or the same stage if there is none. */
	static int next(int stage, int direction) {
		for (int s = stage + direction; s >= 0 && s <= 3; s += direction) {
			if (isOn(s)) {
				return s;
			}
		}
		return stage;
	}

	static boolean isPlainWater(BlockState state) {
		return state.is(Blocks.WATER) && state.getFluidState().isSource();
	}

	/** Open water, also where seagrass reaches the surface. */
	private static boolean canFreeze(BlockState state) {
		return isPlainWater(state) || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS);
	}

	/** Days of frost in the current winter, less what has thawed since, and never more than a whole lake needs. */
	private static double frost(int climate, int y, int seaLevel) {
		double year = SeasonView.SERVER.year;
		if (Math.abs(year - frostYear) > 0.0005) {
			frostYear = year;
			FROST.clear();
		}
		int key = Math.max(y, seaLevel) << 3 | climate;
		if (!FROST.containsKey(key)) {
			double most = (Settings.ICE_SHORE.get() / REACH + AFTER[3] + 2 * RECENT) / Settings.ICE_SPEED.get();
			double freeze = Settings.ICE_FREEZE_BELOW.get();
			double thaw = Math.max(Settings.ICE_THAW_ABOVE.get(), freeze);
			double days = 0;
			for (int i = STEPS - 1; i >= 0; i--) {
				double air = Climate.airTemperature(Curves.wrap(year - i / (double) STEPS), climate, y, seaLevel);
				days = air < freeze ? Math.min(most, days + DAYS_PER_STEP) : air > thaw ? Math.max(0, days - DAYS_PER_STEP * THAW_FACTOR) : days;
			}
			FROST.put(key, days);
		}
		return FROST.get(key);
	}

	/** Days since the first ice at this place, or less than zero if there should be none. */
	private static double age(ServerLevel level, LevelChunk chunk, Surroundings around, BlockPos pos) {
		if (!Settings.ICE.on() || !anyStage()) {
			return -1;
		}
		Holder<Biome> biome = Columns.biome(chunk, pos.getX(), pos.getY() + 1, pos.getZ());
		int column = Surroundings.column(pos.getX(), pos.getZ());
		double shore = around.shore(column);
		if (shore > Settings.ICE_SHORE.get() || Climate.isSnowyAllYear(biome)) {
			return -1;
		}
		double frost = 0;
		double freezing = 0;
		for (int climate = 0; climate < Climate.COUNT; climate++) {
			double share = around.share(column, climate);
			if (share > 0 && Climate.behaviour(climate).canFreezeLakes()) {
				freezing += share;
				frost += share * frost(climate, pos.getY(), level.getSeaLevel());
			}
		}
		if (freezing <= 0) {
			return -1;
		}
		return Math.min(frost / freezing * Settings.ICE_SPEED.get() - MILD * (1 - freezing) - shore / REACH, (Settings.ICE_SHORE.get() + 1 - shore) * EDGE);
	}

	private static int stageAt(double age) {
		if (age <= 0) {
			return 0;
		}
		int stage = age > AFTER[3] ? 3 : age > AFTER[2] ? 2 : 1;
		int allowed = next(stage + 1, -1);
		return allowed > 0 ? allowed : next(0, 1);
	}

	/** One visit to a column whose highest block is water or ice. */
	static void visit(ServerLevel level, LevelChunk chunk, Surroundings around, BlockPos pos, BlockState state, double air, double days, RandomSource random) {
		int stage = stage(state);
		Tracked tracked = chunk.getAttached(Tracked.TYPE);
		if (stage == 0 ? !canFreeze(state) || air > Settings.DROUGHT_WARM.get() : tracked == null || !tracked.has(Tracked.ICE, pos)) {
			return;
		}
		double age = age(level, chunk, around, pos);
		int wanted = stageAt(age);
		double speed = Settings.ICE_SPEED.get() * days;
		boolean cold = air < Settings.ICE_FREEZE_BELOW.get();
		int now = stage;
		while (now < wanted && cold) {
			int thicker = next(now, 1);
			if (age - AFTER[thicker] > RECENT && random.nextDouble() >= (now == 0 ? CLOSE : THICKEN) * speed) {
				break;
			}
			now = thicker;
		}
		while (now > wanted) {
			boolean recent = Settings.ICE.on() && AFTER[now] - age < RECENT;
			if (!recent && random.nextDouble() >= THAW * (Settings.ICE.on() ? speed : Math.max(speed, days * 4))) {
				break;
			}
			now = next(now, -1);
		}
		put(level, chunk, around, pos, stage, now);
	}

	/** Sets water or ice of ours to what it should be today, without waiting. */
	static void settle(ServerLevel level, LevelChunk chunk, Surroundings around, BlockPos pos, BlockState state) {
		int stage = stage(state);
		if (stage == 0 ? canFreeze(state) : Tracked.of(chunk).has(Tracked.ICE, pos)) {
			put(level, chunk, around, pos, stage, stageAt(age(level, chunk, around, pos)));
		}
	}

	private static void put(ServerLevel level, LevelChunk chunk, Surroundings around, BlockPos pos, int from, int to) {
		if (from == to) {
			return;
		}
		Tracked tracked = Tracked.of(chunk);
		BlockState next = state(to);
		if (from == 0) {
			BlockState plant = chunk.getBlockState(pos);
			if (!plant.is(Blocks.WATER)) {
				tracked.setOriginal(pos, plant);
			}
		} else if (to == 0) {
			BlockState plant = tracked.takeOriginal(pos);
			if (plant != null && plant.canSurvive(level, pos)) {
				next = plant;
			}
		}
		if (Edits.set(level, pos, next)) {
			tracked.put(Tracked.ICE, pos, to == 0 ? 0 : (int) around.shore(Surroundings.column(pos.getX(), pos.getZ())));
			chunk.markUnsaved();
		}
	}
}
