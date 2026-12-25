package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.Settings;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;

/** Runs the surface of a small landscape through whole years inside one tick. */
public class YearTests {
	private static final int FROM = -2;
	private static final int TO = 9;

	/** Grass with a pond, a tree, a hut, and snow, ice and water that a player put there. */
	private static void landscape(GameTestHelper test) {
		Scene.fill(test, FROM, 0, FROM, TO, 1, TO, Blocks.STONE);
		Scene.fill(test, FROM, 2, FROM, TO, 2, TO, Blocks.GRASS_BLOCK);
		Scene.fill(test, FROM, 3, FROM, TO, 12, TO, Blocks.AIR);
		Scene.fill(test, 0, 2, 0, 2, 2, 2, Blocks.WATER);
		Scene.fill(test, 5, 3, 5, 8, 5, 8, Blocks.OAK_PLANKS);
		test.setBlock(6, 3, 2, Blocks.OAK_LOG);
		test.setBlock(6, 4, 2, Blocks.OAK_LOG);
		for (BlockPos leaf : BlockPos.betweenClosed(5, 5, 1, 7, 6, 3)) {
			test.setBlock(leaf.immutable(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 4));
		}
		test.setBlock(new BlockPos(0, 3, 6), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3));
		test.setBlock(1, 2, 7, Blocks.ICE);
		test.setBlock(3, 2, 7, Blocks.WATER);
		test.setBlock(0, 3, 4, Blocks.SNOW_BLOCK);
	}

	private static java.util.Set<net.minecraft.world.level.chunk.LevelChunk> chunks(GameTestHelper test) {
		var chunks = new java.util.LinkedHashSet<net.minecraft.world.level.chunk.LevelChunk>();
		for (int x : new int[] {FROM, TO}) {
			for (int z : new int[] {FROM, TO}) {
				chunks.add(Scene.chunk(test, test.absolutePos(new BlockPos(x, 0, z))));
			}
		}
		return chunks;
	}

	private static void year(GameTestHelper test, double from, double to, double daysPerRound) {
		ServerLevel level = test.getLevel();
		RandomSource random = level.getRandom();
		double[] stage = {from};
		for (int round = 0; stage[0] < to; stage[0] += daysPerRound / 6, round++) {
			dev.livingseasons.season.SeasonView.SERVER.year = stage[0] / 12 % 1;
			dev.livingseasons.season.SeasonView.SERVER.stage = (int) stage[0] % 12;
			level.setRainLevel(round % 5 < 2 ? 1 : 0);
			for (int x = FROM; x <= TO; x++) {
				for (int z = FROM; z <= TO; z++) {
					BlockPos at = test.absolutePos(new BlockPos(x, 0, z));
					Columns.visit(level, Scene.chunk(test, at), at.getX(), at.getZ(), random, daysPerRound);
				}
			}
			Work.beginTick();
			Avalanches.tick(level);
			Roofs.tick(level);
			Meltwater.tick(level);
			long ticks = (long) (daysPerRound * 24000);
			for (var chunk : chunks(test)) {
				Tracked tracked = Tracked.of(chunk);
				while (!Canopy.pass(level, chunk, tracked, 100, false)) {
					// Goes on until the trees are up to date.
				}
				Piles.tick(level, chunk, tracked, random, ticks);
				Mud.tick(level, chunk, tracked, ticks);
			}
		}
	}

	@GameTest(skyAccess = true, padding = 6)
	public void playersBlocksSurviveAYearAndTheRestReturns(GameTestHelper test) {
		landscape(test);
		Scene.at(test, 4.5, false, () -> {
			year(test, 4.5, 10.6, 0.25);
			int snow = 0;
			for (int x = FROM; x <= TO; x++) {
				snow += Scene.snow(test, x, 4);
			}
			test.assertTrue(snow > 12 * 5, "deep snow in Mid Winter, found " + snow / 12.0 + " layers on average");
			year(test, 10.6, 16.5, 0.25);
			year(test, 16.4, 16.5, 0.05);
		});
		test.assertValueEqual(Scene.count(test, FROM, TO, 3, 12, Blocks.OAK_LEAVES), 18, "leaves back on the tree");
		test.assertValueEqual(Scene.count(test, FROM, TO, 3, 12, ModBlocks.PUDDLE), 0, "puddles left in summer");
		test.assertValueEqual(Scene.count(test, FROM, TO, 2, 2, Blocks.MUD), 0, "mud left in summer");
		test.assertBlockProperty(new BlockPos(0, 3, 6), SnowLayerBlock.LAYERS, 3);
		test.assertBlockPresent(Blocks.ICE, 1, 2, 7);
		test.assertBlockPresent(Blocks.WATER, 3, 2, 7);
		test.assertBlockPresent(Blocks.SNOW_BLOCK, 0, 3, 4);
		test.assertValueEqual(Scene.count(test, 0, 2, 2, 2, Blocks.WATER), 9, "pond");
		test.assertValueEqual(Scene.count(test, FROM, TO, 3, 12, Blocks.SNOW), 1, "snow left in summer");
		test.assertValueEqual(Scene.count(test, FROM, TO, 2, 2, ModBlocks.THIN_ICE) + Scene.count(test, FROM, TO, 2, 2, ModBlocks.LAKE_ICE), 0, "ice left in summer");
		for (var pile : ModBlocks.PILES) {
			test.assertValueEqual(Scene.count(test, FROM, TO, 3, 12, pile), 0, "leaves left in summer");
		}
		test.assertValueEqual(Scene.count(test, FROM, TO, 3, 12, Blocks.WATER), 0, "water above the ground");
		test.killAllEntities();
		test.succeed();
	}

	/** Every switch off in turn, then on again, in the same landscape. */
	@GameTest(skyAccess = true, padding = 6)
	public void everySwitchCanBeTurnedOffAndOn(GameTestHelper test) {
		landscape(test);
		Scene.at(test, 9, false, () -> {
			year(test, 7.5, 10.5, 1);
			for (Setting setting : Settings.all()) {
				if (setting.type == Setting.Type.SWITCH && !setting.isClient()) {
					Scene.set(setting, 1 - setting.defaultValue);
					year(test, 10, 14, 6);
					Scene.set(setting, setting.defaultValue);
				}
			}
			year(test, 12, 16.5, 0.25);
		});
		test.assertValueEqual(Scene.count(test, FROM, TO, 3, 12, Blocks.SNOW), 1, "snow left in summer");
		test.killAllEntities();
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 6)
	public void snowMeltsWhenAccumulationIsSwitchedOff(GameTestHelper test) {
		landscape(test);
		Scene.at(test, 9, false, () -> {
			year(test, 9, 10.5, 0.5);
			Scene.set(Settings.SNOW, 0);
			Scene.set(Settings.ICE, 0);
			for (int i = 0; i < 6; i++) {
				year(test, 10.4, 10.9, 0.25);
			}
			test.assertValueEqual(Scene.count(test, FROM, TO, 3, 12, Blocks.SNOW), 1, "snow left");
			test.assertValueEqual(Scene.count(test, 0, 2, 2, 2, Blocks.WATER), 9, "pond");
		});
		test.killAllEntities();
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 6)
	public void extremeValuesDoNotCrash(GameTestHelper test) {
		landscape(test);
		for (boolean highest : new boolean[] {false, true}) {
			Scene.at(test, 9, false, () -> {
				for (Setting setting : Settings.all()) {
					if (!setting.isClient() && setting.type != Setting.Type.SWITCH) {
						Settings.ACTIVE.set(setting, highest ? setting.max : setting.min);
					}
				}
				WorldSystems.settingsChanged();
				year(test, 0, 12, 4);
				BlockPos middle = test.absolutePos(new BlockPos(4, 3, 4));
				Rooms.at(test.getLevel(), middle);
				HeatSources.around(test.getLevel(), middle, Settings.HEAT_RADIUS.whole());
				WindField.exposure(test.getLevel(), middle.getX(), middle.getY(), middle.getZ());
			});
		}
		test.killAllEntities();
		test.succeed();
	}
}
