package dev.livingseasons.world;

import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.SettingValues;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Shared building blocks for the tests. Everything that depends on a season runs inside one tick and restores it. */
final class Scene {
	static final double MID_SPRING = 1.5;
	static final double MID_SUMMER = 4.5;
	static final double MID_AUTUMN = 7.5;
	static final double MID_WINTER = 10.5;

	private Scene() {
	}

	interface Body {
		void run() throws Exception;
	}

	/** Runs the body at the given point of the year (0 to 12 stages), then puts date, weather and settings back. */
	static void at(GameTestHelper test, double stages, boolean rain, Body body) {
		SeasonView view = SeasonView.SERVER;
		double year = view.year;
		int stage = view.stage;
		double wind = view.windSpeed;
		boolean blizzard = view.blizzard;
		long dry = view.dryTicks;
		SettingValues before = Settings.ACTIVE.copy();
		ServerLevel level = test.getLevel();
		view.year = stages / 12;
		view.stage = (int) stages;
		view.blizzard = false;
		view.dryTicks = 0;
		level.setRainLevel(rain ? 1 : 0);
		Work.beginTick();
		if (test.getTick() == 0) {
			open(test);
			biome(test, Biomes.PLAINS);


		}
		try {
			body.run();
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException(e);
		} finally {
			view.year = year;
			view.stage = stage;
			view.windSpeed = wind;
			view.blizzard = blizzard;
			view.dryTicks = dry;
			level.setRainLevel(0);
			for (Setting setting : Settings.all()) {
				Settings.ACTIVE.set(setting, before.get(setting));
			}
			WorldSystems.settingsChanged();
		}
	}

	/** Climates blend into each other, so a biome has to reach well beyond the test and down to the ground below it. */
	static void biome(GameTestHelper test, ResourceKey<Biome> biome) {
		for (int i = 0; i < 25; i++) {
			int x = -40 + i % 5 * 18;
			int z = -40 + i / 5 * 18;
			// One command may only change so much.
			biome(test, biome, new BlockPos(x, -26, z), new BlockPos(x + 18, 16, z + 18));
		}
	}

	private static void biome(GameTestHelper test, ResourceKey<Biome> biome, BlockPos from, BlockPos to) {
		var holder = test.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biome);
		BlockPos first = test.absolutePos(from);
		BlockPos last = test.absolutePos(to);
		for (int x = first.getX() >> 4; x <= last.getX() + 3 >> 4; x++) {
			for (int z = first.getZ() >> 4; z <= last.getZ() + 3 >> 4; z++) {
				test.getLevel().getChunk(x, z);
			}
		}
		FillBiomeCommand.fill(test.getLevel(), first, last, holder);
		Surroundings.clear();
	}

	/** Removes the walls the test framework puts around the area, which would stop wind and seal holes. */
	static void open(GameTestHelper test) {
		for (BlockPos pos : BlockPos.betweenClosed(-1, 0, -1, 8, 9, 8)) {
			if (test.getBlockState(pos).is(Blocks.BARRIER)) {
				test.setBlock(pos.immutable(), Blocks.AIR);
			}
		}
	}

	static void set(Setting setting, double value) {
		Settings.ACTIVE.set(setting, value);
		WorldSystems.settingsChanged();
	}

	static LevelChunk chunk(GameTestHelper test, BlockPos absolute) {
		return test.getLevel().getChunkAt(absolute);
	}

	static void floor(GameTestHelper test, int from, int to, int y, Block block) {
		fill(test, from, y, from, to, y, to, block);
	}

	static void fill(GameTestHelper test, int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
		BlockState state = block.defaultBlockState();
		for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
			test.setBlock(pos.immutable(), state);
		}
	}

	/** A closed box of the given block, seven blocks wide, standing at 0 to 6 with its floor at y 1. */
	static void box(GameTestHelper test, Block walls, Block roof) {
		fill(test, 0, 1, 0, 6, 5, 6, walls);
		fill(test, 1, 2, 1, 5, 4, 5, Blocks.AIR);
		fill(test, 0, 5, 0, 6, 5, 6, roof);
	}

	static int snow(GameTestHelper test, int x, int z) {
		BlockPos pos = test.absolutePos(new BlockPos(x, 0, z));
		return SnowCover.depth(chunk(test, pos), pos.getX(), pos.getZ());
	}

	static int addSnow(GameTestHelper test, int x, int z, int layers) {
		BlockPos pos = test.absolutePos(new BlockPos(x, 0, z));
		int added = SnowCover.add(test.getLevel(), chunk(test, pos), pos.getX(), pos.getZ(), layers, false);
		Avalanches.check(pos.getX(), pos.getZ());
		return added;
	}

	static int settle(GameTestHelper test) {
		int ticks = 0;
		do {
			Work.beginTick();
			Avalanches.tick(test.getLevel());
			ticks++;
		} while (Avalanches.waiting() > 0 && ticks < 20000);
		return ticks;
	}

	static int count(GameTestHelper test, int from, int to, int y0, int y1, Block block) {
		int found = 0;
		for (BlockPos pos : BlockPos.betweenClosed(from, y0, from, to, y1, to)) {
			if (test.getBlockState(pos).is(block)) {
				found++;
			}
		}
		return found;
	}
}
