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
			BlockPos centre = test.absolutePos(new BlockPos(3, 0, 3));
			for (int i = 0; i < 200; i++) {
				Columns.visit(test.getLevel(), Scene.chunk(test, centre), centre.getX(), centre.getZ(), test.getLevel().getRandom(), 0.2);
			}
			test.assertBlockPresent(Blocks.WATER, 3, 3, 3);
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
