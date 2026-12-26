package dev.livingseasons.world;

import dev.livingseasons.block.CrackingLakeIceBlock;
import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.settings.Settings;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

public class IceTests {
	private static void lake(GameTestHelper test, Block ice) {
		Scene.fill(test, 0, 1, 0, 7, 3, 7, Blocks.STONE);
		Scene.fill(test, 1, 2, 1, 6, 2, 6, Blocks.WATER);
		Scene.fill(test, 1, 3, 1, 6, 3, 6, ice);
	}

	@GameTest(skyAccess = true, maxTicks = 100)
	public void thinIceBreaksAfterTwoSeconds(GameTestHelper test) {
		lake(test, ModBlocks.THIN_ICE);
		test.spawnWithNoFreeWill(EntityTypes.PIG, 3.5F, 4, 3.5F);
		test.runAfterDelay(9, () -> test.assertBlockProperty(new BlockPos(3, 3, 3), CrackingLakeIceBlock.CRACKS, 1));
		test.runAfterDelay(34, () -> test.assertBlockPresent(ModBlocks.THIN_ICE, 3, 3, 3));
		test.runAfterDelay(50, () -> {
			test.assertBlockPresent(Blocks.WATER, 3, 3, 3);
			test.assertBlockPresent(ModBlocks.THIN_ICE, 6, 3, 6);
			test.succeed();
		});
	}

	@GameTest(skyAccess = true, maxTicks = 100)
	public void lakeIceHoldsOne(GameTestHelper test) {
		lake(test, ModBlocks.LAKE_ICE);
		test.spawnWithNoFreeWill(EntityTypes.PIG, 3.5F, 4, 3.5F);
		test.runAfterDelay(80, () -> {
			test.assertBlockPresent(ModBlocks.LAKE_ICE, 3, 3, 3);
			test.assertBlockProperty(new BlockPos(3, 3, 3), CrackingLakeIceBlock.CRACKS, 0);
			test.succeed();
		});
	}

	@GameTest(skyAccess = true, maxTicks = 100)
	public void lakeIceBreaksUnderTwo(GameTestHelper test) {
		lake(test, ModBlocks.LAKE_ICE);
		test.spawnWithNoFreeWill(EntityTypes.PIG, 2.5F, 4, 2.5F);
		test.spawnWithNoFreeWill(EntityTypes.PIG, 5.5F, 4, 5.5F);
		test.runAfterDelay(60, () -> {
			test.assertBlockPresent(Blocks.WATER, 2, 3, 2);
			test.succeed();
		});
	}

	@GameTest(skyAccess = true, maxTicks = 100)
	public void deepFreezeHoldsEveryone(GameTestHelper test) {
		lake(test, Blocks.ICE);
		for (int i = 0; i < 4; i++) {
			test.spawnWithNoFreeWill(EntityTypes.PIG, 2.5F + i, 4, 3.5F);
		}
		test.runAfterDelay(80, () -> {
			test.assertValueEqual(Scene.count(test, 1, 6, 3, 3, Blocks.ICE), 36, "ice blocks");
			test.succeed();
		});
	}

	private static void visitAll(GameTestHelper test, int rounds, double days) {
		ServerLevel level = test.getLevel();
		for (int round = 0; round < rounds; round++) {
			for (int x = 1; x <= 6; x++) {
				for (int z = 1; z <= 6; z++) {
					BlockPos at = test.absolutePos(new BlockPos(x, 0, z));
					LevelChunk chunk = Scene.chunk(test, at);
					Columns.visit(level, chunk, at.getX(), at.getZ(), level.getRandom(), days);
				}
			}
		}
	}

	@GameTest(skyAccess = true)
	public void lakesFreezeFromTheShoreAndThaw(GameTestHelper test) {
		lake(test, Blocks.WATER);
		Scene.at(test, 9.8, false, () -> {
			visitAll(test, 400, 0.1);
			test.assertValueEqual(Scene.count(test, 1, 6, 3, 3, Blocks.ICE), 36, "deep frozen blocks");
			test.assertValueEqual(Scene.count(test, 1, 6, 2, 2, Blocks.WATER), 36, "water below stays");
		});
		Scene.at(test, 1.5, false, () -> {
			visitAll(test, 200, 0.1);
			test.assertValueEqual(Scene.count(test, 1, 6, 3, 3, Blocks.WATER), 36, "water after the thaw");
		});
		test.succeed();
	}

	/** Lets a lake that lies across several chunks freeze and thaw, and looks for places where the ice ends in a wall. */
	@GameTest(skyAccess = true, padding = 20)
	public void iceHasNoEdgesAtChunkBorders(GameTestHelper test) {
		int from = -13;
		int to = 16;
		Scene.fill(test, from - 1, 1, from - 1, to + 1, 1, to + 1, Blocks.STONE);
		Scene.fill(test, from - 1, 2, from - 1, to + 1, 2, to + 1, Blocks.STONE);
		Scene.fill(test, from, 2, from, to, 2, to, Blocks.WATER);
		int size = to - from + 1;
		int[][] stages = new int[size][size];
		int[] partly = new int[1];
		test.assertValueEqual(Scene.count(test, from, to, 2, 2, Blocks.WATER), size * size, "water blocks");
		for (double stage = 8; stage < 12.99; stage += 0.01) {
			double now = stage;
			Scene.at(test, now % 12, false, () -> {
				int ice = 0;
				for (int x = 0; x < size; x++) {
					for (int z = 0; z < size; z++) {
						BlockPos at = test.absolutePos(new BlockPos(x + from, 2, z + from));
						LevelChunk chunk = Scene.chunk(test, at);
						LakeIce.settle(test.getLevel(), chunk, Surroundings.of(test.getLevel(), chunk), at, chunk.getBlockState(at));
						stages[x][z] = LakeIce.stage(chunk.getBlockState(at));
						ice += stages[x][z] > 0 ? 1 : 0;
						int step = Math.max(x > 0 ? Math.abs(stages[x][z] - stages[x - 1][z]) : 0, z > 0 ? Math.abs(stages[x][z] - stages[x][z - 1]) : 0);
						test.assertTrue(step <= 1, "a step of " + step + " stages at " + x + " " + z + " on stage " + now + ", shore "
								+ Surroundings.of(test.getLevel(), chunk).shore(Surroundings.column(at.getX(), at.getZ())) + ", stage " + stages[x][z] + " at " + at);
					}
				}
				partly[0] += ice > size * size / 5 && ice < size * size * 4 / 5 ? 1 : 0;
			});
		}
		test.assertTrue(partly[0] > 3, "times with a partly frozen lake: " + partly[0]);
		test.succeed();
	}

	@GameTest(skyAccess = true)
	public void seagrassFreezesOverAndComesBack(GameTestHelper test) {
		lake(test, Blocks.WATER);
		test.setBlock(3, 2, 3, Blocks.DIRT);
		test.setBlock(3, 3, 3, Blocks.SEAGRASS);
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			visitAll(test, 200, 0.1);
			test.assertBlockPresent(Blocks.ICE, 3, 3, 3);
		});
		Scene.at(test, 2.5, false, () -> {
			visitAll(test, 200, 0.1);
			test.assertBlockPresent(Blocks.SEAGRASS, 3, 3, 3);
		});
		test.succeed();
	}

	@GameTest(skyAccess = true)
	public void desertsStayFreeOfSnowAndIce(GameTestHelper test) {
		lake(test, Blocks.WATER);
		Scene.at(test, Scene.MID_WINTER, true, () -> {
			Scene.biome(test, Biomes.DESERT);
			visitAll(test, 100, 0.2);
			test.assertValueEqual(Scene.count(test, 1, 6, 3, 3, Blocks.WATER), 36, "water blocks");
			test.assertValueEqual(Scene.count(test, 0, 7, 4, 6, Blocks.SNOW), 0, "snow");
		});
		test.succeed();
	}

	@GameTest(skyAccess = true)
	public void switchedOffStagesAreSkipped(GameTestHelper test) {
		lake(test, Blocks.WATER);
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			Scene.set(Settings.ICE_THIN, 0);
			Scene.set(Settings.ICE_DEEP, 0);
			visitAll(test, 300, 0.1);
			test.assertValueEqual(Scene.count(test, 1, 6, 3, 3, ModBlocks.LAKE_ICE), 36, "lake ice");
			Scene.set(Settings.ICE, 0);
			visitAll(test, 200, 0.1);
			test.assertValueEqual(Scene.count(test, 1, 6, 3, 3, Blocks.WATER), 36, "water once ice is switched off");
		});
		test.succeed();
	}

	@GameTest
	public void waterIndoorsNeverFreezes(GameTestHelper test) {
		Scene.box(test, Blocks.OAK_PLANKS, Blocks.OAK_PLANKS);
		Scene.fill(test, 1, 1, 1, 5, 1, 5, Blocks.WATER);
		Scene.at(test, Scene.MID_WINTER, true, () -> {
			visitAll(test, 100, 0.2);
			test.assertValueEqual(Scene.count(test, 1, 5, 1, 1, Blocks.WATER), 25, "water blocks");
		});
		test.succeed();
	}
}
