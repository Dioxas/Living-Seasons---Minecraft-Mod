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
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Snow, avalanches, roofs, meltwater, leaf piles and fire. */
public class WorldTests {
	@GameTest(skyAccess = true, padding = 4)
	public void twelveLayersHoldThirteenDropToFive(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.STONE);
			test.assertValueEqual(Scene.addSnow(test, 4, 4, 12), 12, "layers added");
			Scene.settle(test);
			test.assertValueEqual(Scene.snow(test, 4, 4), 12, "a difference of 12 is stable");
			Scene.addSnow(test, 4, 4, 1);
			Scene.settle(test);
			test.assertValueEqual(Scene.snow(test, 4, 4), 5, "eight of 13 layers fall at once");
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

	/** A hillside of two blocks per step above a walled plain. One layer too many brings all of its snow down. */
	@GameTest(skyAccess = true, padding = 14)
	public void avalancheRunsDownToThePlain(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			Scene.fill(test, -9, 1, -3, 17, 18, 10, Blocks.STONE);
			Scene.fill(test, -8, 2, -2, 16, 18, 9, Blocks.AIR);
			for (int x = -8; x < -2; x++) {
				Scene.fill(test, x, 2, -2, x, 1 + 2 * (-2 - x), 9, Blocks.STONE);
			}
			int before = 0;
			for (int x = -8; x <= 16; x++) {
				for (int z = -2; z <= 9; z++) {
					before += Scene.addSnow(test, x, z, 12);
				}
			}
			before += Scene.addSnow(test, -8, 4, 1);
			int ticks = Scene.settle(test);
			int after = 0;
			for (int x = -8; x <= 16; x++) {
				for (int z = -2; z <= 9; z++) {
					int snow = Scene.snow(test, x, z);
					after += snow;
					test.assertTrue(x >= -4 || snow <= 4, "layers left on the slope at " + x + " " + z + ": " + snow);
				}
			}
			test.assertValueEqual(after, before, "layers in total");
			test.assertTrue(Scene.snow(test, -2, 4) > Scene.snow(test, 10, 4), "the debris slopes away from the hill");
			test.assertTrue(Math.abs(Scene.snow(test, 2, 4) - Scene.snow(test, 3, 4)) <= 3, "without a wall");
			test.assertTrue(ticks > 5 && ticks < 600, "ticks until it came to rest: " + ticks);
		});
		test.succeed();
	}

	private static void walledFloor(GameTestHelper test) {
		Scene.fill(test, -4, 1, -4, 11, 1, 11, Blocks.STONE);
		Scene.fill(test, -4, 2, -4, 11, 6, -4, Blocks.STONE);
		Scene.fill(test, -4, 2, 11, 11, 6, 11, Blocks.STONE);
		Scene.fill(test, -4, 2, -4, -4, 6, 11, Blocks.STONE);
		Scene.fill(test, 11, 2, -4, 11, 6, 11, Blocks.STONE);
		Scene.fill(test, -3, 2, -3, 10, 6, 10, Blocks.AIR);
	}

	/** Lets it snow on a walled floor from -3 to 10 and returns the depth of every column. */
	private static int[][] snowfall(GameTestHelper test, int rounds, double days) {
		return snowfall(test, rounds, days, true);
	}

	private static int[][] snowfall(GameTestHelper test, int rounds, double days, boolean build) {
		if (build) {
			walledFloor(test);
		}
		ServerLevel level = test.getLevel();
		for (int i = 0; i < rounds * 196; i++) {
			BlockPos at = test.absolutePos(new BlockPos(level.getRandom().nextInt(14) - 3, 0, level.getRandom().nextInt(14) - 3));
			Columns.visit(level, Scene.chunk(test, at), at.getX(), at.getZ(), level.getRandom(), days);
		}
		int[][] depth = new int[14][14];
		for (int x = 0; x < 14; x++) {
			for (int z = 0; z < 14; z++) {
				depth[x][z] = Scene.snow(test, x - 3, z - 3);
			}
		}
		return depth;
	}

	private static int largestStep(int[][] depth) {
		int step = 0;
		for (int x = 1; x < 14; x++) {
			for (int z = 1; z < 14; z++) {
				step = Math.max(step, Math.max(Math.abs(depth[x][z] - depth[x - 1][z]), Math.abs(depth[x][z] - depth[x][z - 1])));
			}
		}
		return step;
	}

	private static int total(int[][] depth) {
		int total = 0;
		for (int[] row : depth) {
			for (int layers : row) {
				total += layers;
			}
		}
		return total;
	}

	@GameTest(skyAccess = true, padding = 14)
	public void snowLiesEvenlyOnFlatGround(GameTestHelper test) {
		for (int run = 0; run < 5; run++) Scene.at(test, Scene.MID_WINTER, true, () -> {
			int[][] even = snowfall(test, 30, 0.085);
			test.assertTrue(total(even) > 196 * 4, "it must have snowed");
			test.assertTrue(largestStep(even) <= 2, "largest step on flat ground: " + largestStep(even));
			Scene.set(Settings.SNOW_EVEN, 0);
			int[][] rough = snowfall(test, 30, 0.085);
			test.assertTrue(largestStep(rough) > largestStep(even), "the switch must make a difference");
			double ratio = total(even) / (double) total(rough);
			test.assertTrue(ratio > 0.8 && ratio < 1.25, "even snow must be as deep on average, ratio " + ratio);
		});
		test.succeed();
	}

	/** A busy server visits few columns, and each visit then brings a lot of snow at once. */
	@GameTest(skyAccess = true, padding = 14)
	public void snowOfFewHeavyVisitsSpreadsOut(GameTestHelper test) {
		for (int run = 0; run < 5; run++) Scene.at(test, Scene.MID_WINTER, true, () -> {
			Scene.set(Settings.SNOW_SETTLE, 0);
			int[][] depth = snowfall(test, 0, 0);
			BlockPos middle = test.absolutePos(new BlockPos(4, 0, 4));
			for (int i = 0; i < 4; i++) {
				Columns.visit(test.getLevel(), Scene.chunk(test, middle), middle.getX(), middle.getZ(), test.getLevel().getRandom(), 15);
			}
			depth = snowfall(test, 0, 0, false);
			test.assertTrue(total(depth) > 196, "it must have snowed");
			test.assertTrue(largestStep(depth) <= 2, "largest step: " + largestStep(depth));
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 14)
	public void blizzardsStillBuildDrifts(GameTestHelper test) {
		double angle = SeasonView.SERVER.windAngle;
		for (int run = 0; run < 5; run++) Scene.at(test, Scene.MID_WINTER, true, () -> {
			SeasonView.SERVER.blizzard = true;
			SeasonView.SERVER.windAngle = Math.PI / 2;
			SeasonView.SERVER.windSpeed = 1;
			int[][] depth = snowfall(test, 15, 0.085);
			boolean east = SeasonView.SERVER.windX() > 0;
			int wall = 0;
			int open = 0;
			for (int z = 2; z < 12; z++) {
				wall += depth[east ? 13 : 0][z];
				open += depth[east ? 3 : 10][z];
			}
			test.assertTrue(wall > open * 1.3, "snow at the wall " + wall + ", in the open " + open);
			test.assertTrue(largestStep(depth) < 8, "a drift must not be a wall: " + largestStep(depth));
		});
		SeasonView.SERVER.windAngle = angle;
		test.succeed();
	}

	@GameTest
	public void onlySpruceAndMangroveStayGreen(GameTestHelper test) {
		test.assertTrue(Piles.colourOf(Blocks.SPRUCE_LEAVES.defaultBlockState()) == null, "spruce");
		test.assertTrue(Piles.colourOf(Blocks.MANGROVE_LEAVES.defaultBlockState()) == null, "mangrove");
		test.assertTrue(Piles.colourOf(Blocks.JUNGLE_LEAVES.defaultBlockState()) != null, "jungle");
		test.assertTrue(Piles.colourOf(Blocks.OAK_LEAVES.defaultBlockState()) != null, "oak");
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
				Piles.tick(test.getLevel(), other, Tracked.of(other), test.getLevel().getRandom(), 1);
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
			Wildfire.clear();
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
			Wildfire.clear();
			Scene.floor(test, 0, 7, 1, ModBlocks.DRY_GRASS);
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
			Wildfire.clear();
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

	@GameTest(skyAccess = true, padding = 2)
	public void greenGrassNeverBurns(GameTestHelper test) {
		Scene.at(test, Scene.MID_SUMMER, false, () -> {
			Wildfire.clear();
			Scene.floor(test, 0, 7, 1, Blocks.GRASS_BLOCK);
			for (int i = 0; i < 200; i++) {
				Wildfire.burn(test.getLevel(), test.absolutePos(new BlockPos(4, 2, 4)), test.getLevel().getRandom());
			}
			test.assertValueEqual(Scene.count(test, 0, 7, 1, 1, Blocks.GRASS_BLOCK), 64, "grass blocks");
			test.assertValueEqual(Scene.count(test, 0, 7, 2, 2, Blocks.FIRE), 0, "fires");
		});
		test.succeed();
	}

	/** Plays the turns of every fire on a dry meadow of 12 by 12 blocks and returns the ticks until the far side burns. */
	private static int race(GameTestHelper test) {
		Wildfire.clear();
		Scene.floor(test, -2, 9, 1, ModBlocks.DRY_GRASS);
		ServerLevel level = test.getLevel();
		test.setBlock(-2, 2, 4, Blocks.FIRE);
		java.util.Map<BlockPos, Integer> next = new java.util.HashMap<>();
		int ticks = 0;
		boolean across = false;
		while (!across && ticks < 3000) {
			ticks++;
			for (BlockPos pos : BlockPos.betweenClosed(-2, 2, -2, 9, 2, 9)) {
				BlockPos at = test.absolutePos(pos);
				if (!level.getBlockState(at).is(Blocks.FIRE)) {
					next.remove(at);
					continue;
				}
				across |= pos.getX() == 9;
				Integer due = next.get(at);
				if (due == null || due <= ticks) {
					if (due != null) {
						level.getBlockState(at).tick(level, at, level.getRandom());
					}
					next.put(at, ticks + Wildfire.delay(level, at, 30 + level.getRandom().nextInt(10)));
				}
			}
		}
		for (int y = 2; y <= 3; y++) {
			Scene.floor(test, -2, 9, y, Blocks.AIR);
		}
		return ticks;
	}

	/** The median, because now and then a single flame goes out before it catches. */
	private static int typicalRace(GameTestHelper test) {
		int[] ticks = new int[5];
		for (int i = 0; i < ticks.length; i++) {
			ticks[i] = race(test);
		}
		java.util.Arrays.sort(ticks);
		return ticks[2];
	}

	@GameTest(skyAccess = true, padding = 6)
	public void fireRacesOverDryGrass(GameTestHelper test) {
		Scene.at(test, Scene.MID_SUMMER, false, () -> {
			// Vanilla only lets fire spread near players, and here are none.
			var rules = test.getLevel().getGameRules();
			var radius = net.minecraft.world.level.gamerules.GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER;
			int usual = rules.get(radius);
			rules.set(radius, -1, test.getLevel().getServer());
			int ticks = typicalRace(test);
			Scene.set(Settings.GRASS_FIRE_SPEED, 1);
			Scene.set(Settings.GRASS_FIRE_CHANCE, 45);
			int before = typicalRace(test);
			rules.set(radius, usual, test.getLevel().getServer());
			org.slf4j.LoggerFactory.getLogger("living_seasons_measure").info("Fire crosses 11 blocks of dry grass in {} ticks, with the values of version 2 in {}", ticks, before);
			test.assertTrue(ticks < 250 && ticks * 2 < before, "ticks to cross the meadow: " + ticks + ", slow fire " + before);
		});
		test.succeed();
	}

	/** Players must not see a chunk before it shows today's season. */
	@GameTest(skyAccess = true)
	public void chunksWaitUntilTheyAreFinished(GameTestHelper test) {
		// Chunks of other tests must not be set to winter here, so the queue is emptied at the real date.
		for (int i = 0; i < 20000 && CatchUp.waiting() > 0; i++) {
			Work.beginTick();
			CatchUp.tick(test.getLevel());
		}
		test.assertValueEqual(CatchUp.waiting(), 0, "chunks in the queue");
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.STONE);
			LevelChunk chunk = Scene.chunk(test, test.absolutePos(new BlockPos(4, 2, 4)));
			Tracked tracked = Tracked.of(chunk);
			int canopy = tracked.canopy;
			tracked.jumped = false;
			tracked.seen = dev.livingseasons.season.SeasonView.SERVER.total;
			test.assertTrue(CatchUp.hold(test.getLevel(), chunk) == null, "a finished chunk is sent at once");
			tracked.seen = -1;
			var held = CatchUp.hold(test.getLevel(), chunk);
			test.assertTrue(held != null && !held.isDone(), "an unfinished chunk waits");
			for (int i = 0; i < 2000 && !held.isDone(); i++) {
				Work.beginTick();
				CatchUp.tick(test.getLevel());
			}
			test.assertTrue(held.isDone(), "it is released");
			test.assertTrue(Scene.snow(test, 4, 4) > 0, "with its snow");
			test.assertTrue(CatchUp.hold(test.getLevel(), chunk) == null, "and does not wait again");
			tracked.canopy = canopy;
		});
		test.succeed();
	}

	private static void visitFloor(GameTestHelper test, int rounds, double days) {
		ServerLevel level = test.getLevel();
		for (int round = 0; round < rounds; round++) {
			for (int x = 0; x <= 7; x++) {
				for (int z = 0; z <= 7; z++) {
					BlockPos at = test.absolutePos(new BlockPos(x, 0, z));
					Columns.visit(level, Scene.chunk(test, at), at.getX(), at.getZ(), level.getRandom(), days);
				}
			}
		}
	}

	@GameTest(skyAccess = true, padding = 2)
	public void grassDriesInSummerAndTurnsGreenInRain(GameTestHelper test) {
		Scene.at(test, 5.5, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.GRASS_BLOCK);
			Scene.set(Settings.DRY_SHARE, 100);
			visitFloor(test, 40, 0.1);
			int dry = Scene.count(test, 0, 7, 1, 1, ModBlocks.DRY_GRASS);
			test.assertTrue(dry > 40, "dry blocks at the end of summer: " + dry);
			test.assertValueEqual(dry + Scene.count(test, 0, 7, 1, 1, Blocks.GRASS_BLOCK), 64, "blocks of grass");
		});
		Scene.at(test, 8, false, () -> {
			visitFloor(test, 60, 0.1);
			test.assertValueEqual(Scene.count(test, 0, 7, 1, 1, Blocks.GRASS_BLOCK), 64, "green blocks in autumn");
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 4)
	public void meltingSnowLeavesPuddlesThatDry(GameTestHelper test) {
		thaw(test, 100, 1, ModBlocks.PUDDLE, 2);
	}

	@GameTest(skyAccess = true, padding = 4)
	public void meltingSnowLeavesMudThatDries(GameTestHelper test) {
		thaw(test, 0, 10, Blocks.MUD, 1);
	}

	/** Where puddles and mud form depends on the place, so the settings here put them everywhere. */
	private static void thaw(GameTestHelper test, double puddleShare, double mudSpread, net.minecraft.world.level.block.Block wanted, int y) {
		Scene.at(test, 1.4, false, () -> {
			Scene.fill(test, -1, 1, -1, 8, 1, 8, Blocks.GRASS_BLOCK);
			Scene.set(Settings.PUDDLE_SHARE, puddleShare);
			Scene.set(Settings.MUD_SPREAD, mudSpread);
			for (int x = 0; x <= 7; x++) {
				for (int z = 0; z <= 7; z++) {
					Scene.addSnow(test, x, z, 3);
				}
			}
			int most = 0;
			for (int i = 0; i < 200; i++) {
				visitFloor(test, 1, 0.05);
				most = Math.max(most, Scene.count(test, 0, 7, y, y, wanted));
			}
			test.assertValueEqual(Scene.count(test, 0, 7, 2, 2, Blocks.SNOW), 0, "snow left");
			test.assertTrue(most > 12, "at most " + most + " at once");
			visitFloor(test, 200, 0.1);
			for (int x : new int[] {0, 7}) {
				for (int z : new int[] {0, 7}) {
					LevelChunk chunk = Scene.chunk(test, test.absolutePos(new BlockPos(x, 0, z)));
					Mud.dry(test.getLevel(), chunk, Tracked.of(chunk), 1);
				}
			}
			test.assertValueEqual(Scene.count(test, 0, 7, 2, 2, ModBlocks.PUDDLE), 0, "puddles after three weeks");
			test.assertValueEqual(Scene.count(test, 0, 7, 1, 1, Blocks.GRASS_BLOCK), 64, "grass blocks again");
		});
		test.succeed();
	}

	private static void trees(GameTestHelper test, boolean jumped) {
		for (int x : new int[] {0, 7}) {
			for (int z : new int[] {0, 7}) {
				LevelChunk chunk = Scene.chunk(test, test.absolutePos(new BlockPos(x, 0, z)));
				while (!Canopy.pass(test.getLevel(), chunk, Tracked.of(chunk), 50, jumped)) {
					// Goes on until the trees are up to date.
				}
			}
		}
	}

	@GameTest(skyAccess = true, padding = 4)
	public void leavesFallAsBlocksAndGrowBack(GameTestHelper test) {
		BlockState oak = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 3);
		Scene.at(test, 7.6, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.STONE);
			Scene.fill(test, 4, 2, 4, 4, 5, 4, Blocks.OAK_LOG);
			for (BlockPos pos : BlockPos.betweenClosed(3, 5, 3, 5, 6, 5)) {
				if (!test.getBlockState(pos).is(Blocks.OAK_LOG)) {
					test.setBlock(pos.immutable(), oak);
				}
			}
			test.setBlock(new BlockPos(1, 5, 1), Blocks.BIRCH_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
			test.setBlock(new BlockPos(1, 5, 6), Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
			trees(test, false);
			int left = Scene.count(test, 0, 7, 2, 7, Blocks.OAK_LEAVES);
			test.assertTrue(left > 0 && left < 17, "in Mid Autumn part of the leaves is gone, left " + left);
		});
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			trees(test, false);
			test.assertValueEqual(Scene.count(test, 0, 7, 2, 7, Blocks.OAK_LEAVES), 0, "leaves in winter");
			test.assertValueEqual(Scene.count(test, 0, 7, 2, 7, Blocks.BIRCH_LEAVES), 0, "placed leaves in winter");
			test.assertBlockPresent(Blocks.SPRUCE_LEAVES, 1, 5, 6);
			test.assertTrue(pileLayers(test) > 6, "layers on the ground: " + pileLayers(test));
			// Whatever is built where a leaf was stays.
			test.setBlock(5, 6, 5, Blocks.GLASS);
		});
		Scene.at(test, 3.5, false, () -> {
			trees(test, false);
			test.assertValueEqual(Scene.count(test, 0, 7, 2, 7, Blocks.OAK_LEAVES), 16, "leaves in summer");
			test.assertTrue(test.getBlockState(new BlockPos(3, 5, 3)).equals(oak), "exactly the same state");
			test.assertBlockPresent(Blocks.BIRCH_LEAVES, 1, 5, 1);
			test.assertBlockPresent(Blocks.GLASS, 5, 6, 5);
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 4)
	public void leavesFallAgainWhereNobodyWasForAYear(GameTestHelper test) {
		LevelChunk chunk = Scene.chunk(test, test.absolutePos(new BlockPos(4, 0, 4)));
		Scene.at(test, 8.3, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.STONE);
			Scene.fill(test, 4, 2, 4, 4, 5, 4, Blocks.OAK_LOG);
			for (int y = 6; y <= 11; y++) {
				test.setBlock(new BlockPos(4, y, 4), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, y - 5));
			}
			CatchUp.run(test.getLevel(), chunk);
			test.assertFalse(Tracked.of(chunk).bare.isEmpty(), "some leaves must have fallen");
			int first = Tracked.of(chunk).count(Tracked.PILE);
			CatchUp.run(test.getLevel(), chunk);
			test.assertValueEqual(Tracked.of(chunk).count(Tracked.PILE), first, "piles after a second look");
			// As if the last visit was in winter: old piles gone, the tree still bare.
			Tracked.of(chunk).autumn = false;
			for (int key : Tracked.of(chunk).map(Tracked.PILE).keySet().toIntArray()) {
				BlockPos at = new BlockPos(chunk.getPos().getBlockX(key & 15), Tracked.keyY(key), chunk.getPos().getBlockZ(key >> 4 & 15));
				Piles.take(test.getLevel(), chunk, at, chunk.getBlockState(at));
			}
			int before = pileLayers(test);
			CatchUp.run(test.getLevel(), chunk);
			test.assertTrue(pileLayers(test) > before, "new leaves under a tree that was still bare");
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 4)
	public void felledTreesDoNotGrowBack(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.STONE);
			Scene.fill(test, 4, 2, 4, 4, 5, 4, Blocks.OAK_LOG);
			test.setBlock(new BlockPos(4, 6, 4), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
			trees(test, false);
			Scene.fill(test, 4, 2, 4, 4, 5, 4, Blocks.AIR);
		});
		Scene.at(test, 3.5, false, () -> {
			trees(test, true);
			test.assertValueEqual(Scene.count(test, 0, 7, 2, 7, Blocks.OAK_LEAVES), 0, "leaves without a trunk");
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 2)
	public void walkingLeavesAClearTrail(GameTestHelper test) {
		Scene.at(test, Scene.MID_AUTUMN, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.STONE);
			BlockState pile = ModBlocks.LEAF_PILE_ORANGE.defaultBlockState().setValue(LeafPileBlock.LAYERS, 6);
			for (int x = 0; x <= 7; x++) {
				for (int z = 0; z <= 7; z++) {
					test.setBlock(new BlockPos(x, 2, z), pile);
				}
			}
			var pig = test.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, 1.5F, 2, 4.5F);
			pig.setDeltaMovement(0.2, 0, 0);
			for (int x = 1; x <= 5; x++) {
				BlockPos at = test.absolutePos(new BlockPos(x, 2, 4));
				for (int step = 0; step < 4; step++) {
					Piles.forgetSteps();
					if (ModBlocks.isPile(test.getLevel().getBlockState(at))) {
						Piles.walked(test.getLevel(), at, test.getLevel().getBlockState(at), pig);
					}
				}
			}
			for (int x = 1; x <= 5; x++) {
				test.assertBlockPresent(Blocks.AIR, x, 2, 4);
				test.assertTrue(test.getBlockState(new BlockPos(x, 2, 3)).getValue(LeafPileBlock.LAYERS) > 6
						&& test.getBlockState(new BlockPos(x, 2, 5)).getValue(LeafPileBlock.LAYERS) > 6, "leaves on both sides of the path");
			}
			test.assertValueEqual(pileLayers(test), 64 * 6, "layers in total");
			BlockPos path = test.absolutePos(new BlockPos(3, 2, 4));
			test.assertFalse(Piles.add(test.getLevel(), path, ModBlocks.LEAF_PILE_ORANGE), "the path must stay clear");
			Piles.clear();
			test.assertTrue(Piles.add(test.getLevel(), path, ModBlocks.LEAF_PILE_ORANGE), "until it is forgotten");
		});
		test.killAllEntities();
		test.succeed();
	}

	private static dev.livingseasons.season.Almanac almanac(GameTestHelper test, net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> biome, double stages) {
		var holder = test.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME).getOrThrow(biome);
		return new dev.livingseasons.season.Almanac(stages / 12, 0.5, holder, 64, 63);
	}

	@GameTest
	public void theCalendarKnowsWhichSeasonsABiomeHas(GameTestHelper test) {
		var biomes = java.util.Map.of(
				net.minecraft.world.level.biome.Biomes.PLAINS, "climate.temperate true true true true",
				net.minecraft.world.level.biome.Biomes.BIRCH_FOREST, "climate.temperate true true true true",
				net.minecraft.world.level.biome.Biomes.DESERT, "climate.desert false true false false",
				net.minecraft.world.level.biome.Biomes.JUNGLE, "climate.tropical true true true false");
		Scene.at(test, Scene.MID_WINTER, false, () -> biomes.forEach((biome, expected) -> {
			var almanac = almanac(test, biome, Scene.MID_WINTER);
			String found = almanac.climate + " " + almanac.works[0] + " " + almanac.works[1] + " " + almanac.works[2] + " " + almanac.works[3];
			test.assertTrue(found.equals(expected), biome.identifier() + ": " + found);
			if (!almanac.works[3]) {
				test.assertTrue(almanac.now.stream().noneMatch(line -> line.key().equals("snow_builds") || line.key().equals("snow")), "snow in " + biome.identifier());
			}
		}));
		test.succeed();
	}

	@GameTest
	public void soggyGroundOfOldWorldsBecomesMud(GameTestHelper test) {
		var id = dev.livingseasons.LivingSeasons.id("soggy_ground");
		test.assertTrue(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(id) == Blocks.MUD, "soggy ground is mud now");
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 4)
	public void nothingOfWinterStaysUnderLeaves(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.GRASS_BLOCK);
			for (int x = 0; x <= 7; x++) {
				for (int z = 0; z <= 7; z++) {
					Scene.addSnow(test, x, z, 11);
				}
			}
		});
		Scene.at(test, 2.5, false, () -> {
			for (BlockPos pos : BlockPos.betweenClosed(0, 6, 0, 7, 6, 7)) {
				test.setBlock(pos.immutable(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
			}
			visitFloor(test, 40, 0.2);
			test.assertValueEqual(Scene.count(test, 0, 7, 2, 4, Blocks.SNOW), 0, "snow under the leaves");
			test.assertBlockProperty(new BlockPos(3, 1, 3), net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY, false);
		});
		test.succeed();
	}

	/** Even when the calendar races, only so many chunks change per real second. */
	@GameTest(skyAccess = true)
	public void changedChunksPerSecondAreLimited(GameTestHelper test) {
		Scene.at(test, 4, false, () -> {
			Scene.set(Settings.CHUNKS_PER_SECOND, Settings.CHUNKS_PER_SECOND.min);
			long total = dev.livingseasons.season.SeasonView.SERVER.total;
			try {
				Turns.tick(test.getLevel());
				int before = Turns.done;
				long start = System.nanoTime();
				int ticks = 0;
				while (System.nanoTime() - start < 200_000_000L) {
					dev.livingseasons.season.SeasonView.SERVER.total += 500;
					Work.beginTick();
					Turns.tick(test.getLevel());
					ticks++;
				}
				int turns = Turns.done - before;
				double most = Settings.CHUNKS_PER_SECOND.min * (System.nanoTime() - start) / 1e9 + Math.max(1, Settings.CHUNKS_PER_SECOND.min / 5) + 1;
				test.assertTrue(ticks > 100 && turns <= most, turns + " chunks in " + ticks + " ticks, allowed " + most);
			} finally {
				dev.livingseasons.season.SeasonView.SERVER.total = total;
			}
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 4)
	public void leavesWaitForLateSnow(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.STONE);
			Scene.fill(test, 4, 2, 4, 4, 5, 4, Blocks.OAK_LOG);
			test.setBlock(new BlockPos(4, 6, 4), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
			trees(test, false);
			Scene.addSnow(test, 4, 4, 5);
			test.assertBlockPresent(Blocks.SNOW, 4, 6, 4);
		});
		Scene.at(test, 3.5, false, () -> {
			trees(test, false);
			test.assertBlockPresent(Blocks.SNOW, 4, 6, 4);
			visitFloor(test, 40, 0.2);
			trees(test, false);
			test.assertBlockPresent(Blocks.OAK_LEAVES, 4, 6, 4);
		});
		test.succeed();
	}
}
