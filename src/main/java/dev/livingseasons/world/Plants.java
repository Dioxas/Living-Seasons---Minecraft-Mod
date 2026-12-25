package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.season.Calendar;
import dev.livingseasons.season.Climate;
import dev.livingseasons.season.Curves;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.SpreadingSnowyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Wild flowers and mushrooms, and how fast crops grow. */
public final class Plants {
	private static final double FLOWERS_PER_DAY = 0.03;
	private static final double WITHER_PER_DAY = 0.5;
	private static final double MUSHROOMS_PER_DAY = 0.06;
	/** Chance that a new kind of flower appears where none grows nearby. */
	private static final double NEW_FLOWER = 0.12;
	private static final int AREA = 4;
	private static final int GLASS_ROOF_HEIGHT = 48;
	private static final int TICKS_PER_HOUR = 1000;
	private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos NEAR = new BlockPos.MutableBlockPos();

	private Plants() {
	}

	/** One visit to open ground: flowers spread from their neighbours in spring and wither when summer ends. */
	static void flowers(ServerLevel level, LevelChunk chunk, BlockPos pos, BlockState ground, BlockState above, double air, double days, RandomSource random) {
		double year = SeasonView.SERVER.year;
		if (above.is(Tags.SPREADING_FLOWERS)) {
			Tracked tracked = chunk.getAttached(Tracked.TYPE);
			if (tracked != null && tracked.has(Tracked.FLOWER, pos) && (Curves.window(year, 0, 0.1, 5, 6.5) < 0.6 || !Settings.FLOWERS.on())
					&& random.nextDouble() < WITHER_PER_DAY * days) {
				tracked.put(Tracked.FLOWER, pos, 0);
				Edits.set(level, pos, Blocks.AIR.defaultBlockState());
				chunk.markUnsaved();
			}
			return;
		}
		if (!Settings.FLOWERS.on() || !above.isAir() || !ground.is(Blocks.GRASS_BLOCK) || air < 5
				|| random.nextDouble() >= FLOWERS_PER_DAY * Settings.FLOWER_SPEED.get() * Curves.window(year, 0.8, 1.6, 3.2, 4.2) * days) {
			return;
		}
		BlockState seed = null;
		int count = 0;
		for (int dx = -AREA; dx <= AREA; dx++) {
			for (int dz = -AREA; dz <= AREA; dz++) {
				for (int dy = -1; dy <= 1; dy++) {
					NEAR.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
					LevelChunk near = level.getChunkSource().getChunkNow(NEAR.getX() >> 4, NEAR.getZ() >> 4);
					if (near == null) {
						continue;
					}
					BlockState state = near.getBlockState(NEAR);
					if (state.is(Tags.SPREADING_FLOWERS) && random.nextInt(++count) == 0) {
						seed = state;
					}
				}
			}
		}
		if (count >= Settings.FLOWER_DENSITY.whole()) {
			return;
		}
		if (seed == null) {
			if (random.nextDouble() >= NEW_FLOWER) {
				return;
			}
			seed = BuiltInRegistries.BLOCK.getRandomElementOf(Tags.SPREADING_FLOWERS, random).map(b -> b.value().defaultBlockState())
					.orElse(Blocks.DANDELION.defaultBlockState());
		}
		if (seed.canSurvive(level, pos) && Edits.set(level, pos, seed)) {
			Tracked.of(chunk).put(Tracked.FLOWER, pos, 1);
			chunk.markUnsaved();
		}
	}

	/** One visit to a forest floor: mushrooms come up in autumn while it rains and for a day afterwards. */
	static void underTree(ServerLevel level, LevelChunk chunk, int x, int top, int z, double days, RandomSource random) {
		if (!Settings.MUSHROOMS.on() || SeasonView.SERVER.dryTicks > Calendar.TICKS_PER_DAY
				|| random.nextDouble() >= MUSHROOMS_PER_DAY * Settings.MUSHROOM_SPEED.get() * Curves.window(SeasonView.SERVER.year, 6, 6.5, 8.3, 9) * days
				|| !Piles.ground(level, chunk, x, top, z, AT) || !chunk.getBlockState(AT).isAir()) {
			return;
		}
		int count = 0;
		for (BlockPos near : BlockPos.betweenClosed(AT.getX() - AREA, AT.getY() - 1, AT.getZ() - AREA, AT.getX() + AREA, AT.getY() + 1, AT.getZ() + AREA)) {
			LevelChunk there = level.getChunkSource().getChunkNow(near.getX() >> 4, near.getZ() >> 4);
			if (there != null && isMushroom(there.getBlockState(near)) && ++count >= Settings.MUSHROOM_DENSITY.whole()) {
				return;
			}
		}
		Block mushroom = random.nextInt(3) == 0 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM;
		// On a bare trunk they would take the place of the leaves.
		if (mushroom.defaultBlockState().canSurvive(level, AT) && !level.getBlockState(NEAR.setWithOffset(AT, Direction.DOWN)).is(BlockTags.LOGS)) {
			Edits.set(level, AT, mushroom.defaultBlockState());
		}
	}

	private static boolean isMushroom(BlockState state) {
		return state.is(Blocks.RED_MUSHROOM) || state.is(Blocks.BROWN_MUSHROOM);
	}

	/** True if random ticks of this block should run through {@link #growth}. */
	public static boolean isSeasonal(ServerLevel level, BlockState state) {
		return state.is(Tags.SEASONAL_CROPS) && level.dimension() == Level.OVERWORLD;
	}

	/** How many times faster than in vanilla a crop grows here. 0 means not at all. */
	public static double growth(ServerLevel level, BlockPos pos, BlockState state) {
		double speed = 1;
		double year = SeasonView.SERVER.year;
		if (Settings.CROPS.on()) {
			double air = Climate.airTemperature(year, level.getBiome(pos), pos.getY(), level.getSeaLevel());
			if (air < Settings.SNOW_BELOW.get() && !Settings.CROPS_WINTER.on()) {
				if (!isGreenhouse(level, pos)) {
					return 0;
				}
				speed = Settings.GREENHOUSE_GROWTH.get();
			} else {
				speed = Settings.at(Settings.CROP_GROWTH, year);
			}
			double autumn = Curves.window(year, 6, 6.4, 8.6, 9);
			if (autumn > 0) {
				if (state.is(Blocks.PUMPKIN_STEM)) {
					speed *= Curves.lerp(autumn, 1, Settings.PUMPKIN_BONUS.get());
				} else if (state.is(Blocks.MELON_STEM)) {
					speed *= Curves.lerp(autumn, 1, Settings.MELON_BONUS.get());
				} else if (state.is(Blocks.SWEET_BERRY_BUSH)) {
					speed *= Curves.lerp(autumn, 1, Settings.BERRY_BONUS.get());
				} else {
					speed *= Curves.lerp(Curves.window(year, 6, 6.2, 6.8, 7.2), 1, Settings.HARVEST_BONUS.get());
				}
			}
			Tracked tracked = level.getChunkAt(pos).getAttached(Tracked.TYPE);
			if (tracked != null && tracked.has(Tracked.SPRING_CROP, pos)) {
				speed *= Settings.PLANTING_BONUS.get();
			}
		}
		return speed * soil(level, pos);
	}

	/** Bonus for plants on ground that burned not long ago. */
	public static double soil(ServerLevel level, BlockPos pos) {
		if (!Settings.SCORCHED.on() || !Settings.WILDFIRES.on()) {
			return 1;
		}
		Tracked tracked = level.getChunkAt(pos).getAttached(Tracked.TYPE);
		if (tracked == null || tracked.count(Tracked.SOIL) == 0) {
			return 1;
		}
		AT.setWithOffset(pos, Direction.DOWN);
		int until = tracked.get(Tracked.SOIL, AT);
		if (until == 0) {
			return 1;
		}
		if (until < SeasonView.SERVER.total / TICKS_PER_HOUR) {
			tracked.put(Tracked.SOIL, AT, 0);
			return 1;
		}
		return Settings.SOIL_BONUS.get();
	}

	/** Burned ground stays fertile for the time set by the player. */
	public static void fertilise(LevelChunk chunk, BlockPos ground) {
		double hours = Settings.SOIL_DAYS.get() * Calendar.TICKS_PER_DAY / TICKS_PER_HOUR;
		Tracked.of(chunk).put(Tracked.SOIL, ground, (int) (SeasonView.SERVER.total / TICKS_PER_HOUR + hours) + 1);
		chunk.markUnsaved();
	}

	/** An enclosed, heated room with glass right above the plant. */
	public static boolean isGreenhouse(ServerLevel level, BlockPos pos) {
		if (!Settings.GREENHOUSE.on()) {
			return false;
		}
		Room room = Rooms.at(level, pos);
		if (!room.enclosed || Settings.GREENHOUSE_HEAT.on() && !room.isHeated()) {
			return false;
		}
		if (!Settings.GREENHOUSE_GLASS.on()) {
			return true;
		}
		AT.set(pos);
		for (int i = 0; i < GLASS_ROOF_HEIGHT; i++) {
			AT.move(Direction.UP);
			if (!room.contains(AT)) {
				return level.getBlockState(AT).is(Tags.GREENHOUSE_ROOFS);
			}
		}
		return false;
	}

	/** Other plants that profit from burned ground: anything bone meal works on, except the grass itself. */
	public static boolean usesSoil(ServerLevel level, BlockState state) {
		return level.dimension() == Level.OVERWORLD && state.getBlock() instanceof BonemealableBlock && !(state.getBlock() instanceof SpreadingSnowyBlock);
	}

	/** Remembers crops that were planted in spring. */
	static void planted(LevelChunk chunk, BlockPos pos, BlockState to) {
		if (to.is(Tags.SEASONAL_CROPS) && SeasonView.SERVER.stage < 3) {
			Tracked.of(chunk).put(Tracked.SPRING_CROP, pos, 1);
		}
	}

	/** Scorched ground heals over while the chunk is unloaded. */
	static void heal(ServerLevel level, LevelChunk chunk, BlockPos pos) {
		if (chunk.getBlockState(pos).is(ModBlocks.SCORCHED_GRASS)) {
			Edits.set(level, pos, Blocks.GRASS_BLOCK.defaultBlockState());
		}
	}
}
