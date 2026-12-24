package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Snow, avalanches, roofs, meltwater, leaf piles and fire. */
public class WorldTests {
	@GameTest(skyAccess = true, padding = 4)
	public void twelveLayersHoldThirteenSlide(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.STONE);
			test.assertValueEqual(Scene.addSnow(test, 4, 4, 12), 12, "layers added");
			Scene.settle(test);
			test.assertValueEqual(Scene.snow(test, 4, 4), 12, "a difference of 12 is stable");
			Scene.addSnow(test, 4, 4, 1);
			Scene.settle(test);
			test.assertValueEqual(Scene.snow(test, 4, 4), 12, "a difference of 13 slides");
			int around = 0;
			for (int x = 3; x <= 5; x++) {
				for (int z = 3; z <= 5; z++) {
					around += Scene.snow(test, x, z);
				}
			}
			test.assertValueEqual(around, 13, "layers in total");
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 14)
	public void largePileSettles(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			Scene.floor(test, -9, 16, 1, Blocks.STONE);
			// Walls keep every layer on the floor.
			Scene.fill(test, -10, 1, -10, 17, 6, -10, Blocks.STONE);
			Scene.fill(test, -10, 1, 17, 17, 6, 17, Blocks.STONE);
			Scene.fill(test, -10, 1, -10, -10, 6, 17, Blocks.STONE);
			Scene.fill(test, 17, 1, -10, 17, 6, 17, Blocks.STONE);
			test.assertValueEqual(Scene.addSnow(test, 4, 4, 500), 500, "layers added");
			Scene.settle(test);
			test.assertValueEqual(Avalanches.waiting(), 0, "queue");
			int total = 0;
			for (int x = -9; x <= 16; x++) {
				for (int z = -9; z <= 16; z++) {
					total += Scene.snow(test, x, z);
				}
			}
			test.assertValueEqual(total, 500, "layers in total");
			test.assertTrue(Scene.snow(test, 4, 4) < 80, "the pile must spread out");
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 4)
	public void eightLayersMakeOneSource(GameTestHelper test) {
		Scene.at(test, 0.5, false, () -> {
			Scene.fill(test, -3, 1, -3, 10, 3, 10, Blocks.STONE);
			test.setBlock(5, 3, 5, Blocks.AIR);
			BlockPos from = test.absolutePos(new BlockPos(1, 4, 1));
			for (int layer = 1; layer <= 8; layer++) {
				test.assertValueEqual(Scene.count(test, -3, 10, 1, 6, Blocks.WATER), 0, "water after " + (layer - 1) + " layers");
				Meltwater.melted(from.getX(), from.getY(), from.getZ());
				Work.beginTick();
				Meltwater.tick(test.getLevel());
			}
			test.assertBlockPresent(Blocks.WATER, 5, 3, 5);
			test.assertValueEqual(Scene.count(test, -3, 10, 1, 6, Blocks.WATER), 1, "water blocks");
			test.assertTrue(test.getBlockState(new BlockPos(5, 3, 5)).getFluidState().isSource(), "must be a source");
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 4)
	public void meltwaterNeverFloodsRoads(GameTestHelper test) {
		Scene.at(test, 0.5, false, () -> {
			Scene.fill(test, -3, 1, -3, 10, 3, 10, Blocks.STONE);
			test.setBlock(5, 3, 5, Blocks.AIR);
			test.setBlock(5, 2, 5, Blocks.DIRT_PATH);
			BlockPos from = test.absolutePos(new BlockPos(1, 4, 1));
			Meltwater.clear();
			for (int layer = 0; layer < 24; layer++) {
				Meltwater.melted(from.getX(), from.getY(), from.getZ());
			}
			Work.beginTick();
			Meltwater.tick(test.getLevel());
			test.assertValueEqual(Scene.count(test, -3, 10, 1, 6, Blocks.WATER), 0, "water blocks");
			Meltwater.clear();
		});
		test.succeed();
	}

	private static int pileLayers(GameTestHelper test) {
		int layers = 0;
		for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 6, 7)) {
			BlockState state = test.getBlockState(pos);
			if (ModBlocks.isPile(state)) {
				layers += state.getValue(LeafPileBlock.LAYERS);
			}
		}
		return layers;
	}

	@GameTest(skyAccess = true, padding = 2)
	public void pilesStopInRainAndKeepEveryLayer(GameTestHelper test) {
		ServerLevel level = test.getLevel();
		Scene.at(test, Scene.MID_AUTUMN, true, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.STONE);
			Scene.fill(test, -1, 1, -1, 8, 2, -1, Blocks.STONE);
			Scene.fill(test, -1, 1, 8, 8, 2, 8, Blocks.STONE);
			Scene.fill(test, -1, 1, -1, -1, 2, 8, Blocks.STONE);
			Scene.fill(test, 8, 1, -1, 8, 2, 8, Blocks.STONE);
			BlockPos start = test.absolutePos(new BlockPos(4, 2, 4));
			for (int i = 0; i < 12; i++) {
				test.assertTrue(Piles.add(level, start, ModBlocks.LEAF_PILE_ORANGE), "layer " + i);
			}
			SeasonView.SERVER.windSpeed = 2;
			Scene.set(Settings.PILE_DRIFT_SPEED, 20);
			Scene.set(Settings.WIND_FOREST, 0);
			blow(test, 400);
			test.assertValueEqual(test.getBlockState(new BlockPos(4, 2, 4)).getValue(LeafPileBlock.LAYERS), 12, "layers in rain");
			level.setRainLevel(0);
			boolean moved = false;
			for (int i = 0; i < 400 && !moved; i++) {
				blow(test, 1);
				moved = !test.getBlockState(new BlockPos(4, 2, 4)).equals(ModBlocks.LEAF_PILE_ORANGE.defaultBlockState().setValue(LeafPileBlock.LAYERS, 12));
			}
			test.assertTrue(moved, "leaves must move once the rain stops");
			blow(test, 500);
			test.assertValueEqual(pileLayers(test), 12, "layers in total");
		});
		test.succeed();
	}

	private static void blow(GameTestHelper test, int ticks) {
		LevelChunk chunk = Scene.chunk(test, test.absolutePos(new BlockPos(4, 2, 4)));
		for (int i = 0; i < ticks; i++) {
			Work.beginTick();
			for (BlockPos corner : new BlockPos[] {new BlockPos(0, 2, 0), new BlockPos(7, 2, 0), new BlockPos(0, 2, 7), new BlockPos(7, 2, 7)}) {
				LevelChunk other = Scene.chunk(test, test.absolutePos(corner));
				Piles.tick(test.getLevel(), other, Tracked.of(other), test.getLevel().getRandom());
				if (other == chunk) {
					break;
				}
			}
		}
	}

	/** A roof of 9x9 with walls around it, so the middle is exactly four blocks from its support. */
	private static void roof(GameTestHelper test, Block material) {
		Scene.floor(test, 0, 8, 1, Blocks.STONE);
		Scene.fill(test, 0, 2, 0, 8, 5, 8, material);
		Scene.fill(test, 1, 2, 1, 7, 4, 7, Blocks.AIR);
	}

	private static boolean collapses(GameTestHelper test, int x, int z, int layers) {
		Scene.set(Settings.ROOF_WARNING, 0);
		Scene.set(Settings.AVALANCHES, 0);
		Scene.addSnow(test, x, z, layers - Scene.snow(test, x, z));
		test.assertValueEqual(Scene.snow(test, x, z), layers, "layers on the roof");
		BlockPos at = test.absolutePos(new BlockPos(x, 5, z));
		Roofs.checkLoad(test.getLevel(), Scene.chunk(test, at), at.getX(), at.getZ());
		Roofs.tick(test.getLevel());
		return !Roofs.isRoof(test.getBlockState(new BlockPos(x, 5, z)));
	}

	@GameTest(skyAccess = true, padding = 3)
	public void woodenRoofHoldsTwentyThree(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			roof(test, Blocks.OAK_PLANKS);
			test.assertFalse(collapses(test, 4, 4, 23), "23 layers must hold");
			test.assertFalse(collapses(test, 2, 4, 40), "close to the wall it must hold");
			test.assertTrue(collapses(test, 4, 4, 24), "24 layers must collapse");
		});
		test.killAllEntities();
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 3)
	public void stoneRoofHoldsFortySeven(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			roof(test, Blocks.STONE_BRICKS);
			test.assertFalse(collapses(test, 4, 4, 47), "47 layers must hold");
			test.assertTrue(collapses(test, 4, 4, 48), "48 layers must collapse");
		});
		test.killAllEntities();
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 3)
	public void naturalTerrainNeverCollapses(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			roof(test, Blocks.STONE);
			collapses(test, 4, 4, 90);
			test.assertBlockPresent(Blocks.STONE, 4, 5, 4);
		});
		test.succeed();
	}

	@GameTest(skyAccess = true)
	public void roofWarnsForAtLeastTenSeconds(GameTestHelper test) {
		test.assertTrue(Settings.ROOF_WARNING.defaultValue >= 10, "warning time");
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 2)
	public void wildfiresOffIsVanillaFire(GameTestHelper test) {
		Scene.at(test, Scene.MID_SUMMER, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.GRASS_BLOCK);
			BlockPos fire = test.absolutePos(new BlockPos(4, 2, 4));
			test.assertTrue(Math.abs(Wildfire.spread(test.getLevel(), fire) - 4) < 0.01, "summer fire spreads four times as fast");
			Scene.set(Settings.WILDFIRES, 0);
			test.assertTrue(Wildfire.spread(test.getLevel(), fire) == 1, "vanilla spread");
			for (int i = 0; i < 400; i++) {
				Wildfire.burn(test.getLevel(), fire, test.getLevel().getRandom());
			}
			test.assertValueEqual(Scene.count(test, 0, 7, 1, 1, Blocks.GRASS_BLOCK), 64, "grass blocks");
			test.assertValueEqual(Scene.count(test, 0, 7, 2, 2, Blocks.FIRE), 0, "fires");
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 2)
	public void dryGrassBurnsAndScorches(GameTestHelper test) {
		Scene.at(test, Scene.MID_SUMMER, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.GRASS_BLOCK);
			BlockPos fire = test.absolutePos(new BlockPos(4, 2, 4));
			for (int i = 0; i < 30; i++) {
				Wildfire.burn(test.getLevel(), fire, test.getLevel().getRandom());
			}
			test.assertBlockPresent(ModBlocks.SCORCHED_GRASS, 4, 1, 4);
			test.assertTrue(Scene.count(test, 0, 7, 2, 2, Blocks.FIRE) > 0, "fire must spread over grass");
			test.assertTrue(Plants.soil(test.getLevel(), fire) == 1.5, "burned ground is fertile");
			test.setBlock(4, 1, 4, Blocks.FARMLAND);
			test.assertTrue(Plants.soil(test.getLevel(), fire) == 1.5, "and stays so after tilling");
			Scene.fill(test, 0, 2, 0, 7, 3, 7, Blocks.AIR);
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 2)
	public void fireBarelySpreadsInWinter(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.GRASS_BLOCK);
			BlockPos fire = test.absolutePos(new BlockPos(4, 2, 4));
			test.assertTrue(Math.abs(Wildfire.spread(test.getLevel(), fire) - 0.1) < 0.01, "winter spread");
			test.assertTrue(Wildfire.dryness(test.getLevel(), fire) <= 0, "grass is not dry");
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 2)
	public void snowBuriesPilesAndGivesThemBack(GameTestHelper test) {
		Scene.at(test, 9.5, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.STONE);
			BlockPos at = test.absolutePos(new BlockPos(4, 2, 4));
			for (int i = 0; i < 6; i++) {
				Piles.add(test.getLevel(), at, ModBlocks.LEAF_PILE_RED);
			}
			Scene.addSnow(test, 4, 4, 5);
			test.assertBlockPresent(Blocks.SNOW, 4, 2, 4);
			SnowCover.remove(test.getLevel(), Scene.chunk(test, at), at.getX(), at.getZ(), 100);
			test.assertBlockProperty(new BlockPos(4, 2, 4), LeafPileBlock.LAYERS, 5);
		});
		test.succeed();
	}
}
