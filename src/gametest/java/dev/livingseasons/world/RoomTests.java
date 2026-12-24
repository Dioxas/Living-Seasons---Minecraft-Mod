package dev.livingseasons.world;

import dev.livingseasons.body.Body;
import dev.livingseasons.body.BodyModel;
import dev.livingseasons.block.MachineBlock;
import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.registry.ModItems;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Rooms, body temperature, machines and greenhouses. */
public class RoomTests {
	private static final BlockPos MIDDLE = new BlockPos(3, 3, 3);

	private static Room room(GameTestHelper test) {
		return Rooms.at(test.getLevel(), test.absolutePos(MIDDLE));
	}

	@GameTest(skyAccess = true)
	public void openDoorsAndTrapdoorsSeal(GameTestHelper test) {
		Scene.box(test, Blocks.STONE_BRICKS, Blocks.OAK_PLANKS);
		test.assertTrue(room(test).enclosed, "a closed box is a room");
		test.assertValueEqual(room(test).size(), 75, "size of the room");
		test.setBlock(new BlockPos(3, 2, 0), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.OPEN, true));
		test.setBlock(new BlockPos(3, 3, 0), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.OPEN, true).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		test.setBlock(new BlockPos(3, 5, 3), Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true));
		test.setBlock(new BlockPos(0, 3, 3), Blocks.GLASS_PANE);
		test.assertTrue(room(test).enclosed, "open door, open trapdoor and glass pane must seal");
		test.succeed();
	}

	@GameTest(skyAccess = true)
	public void fencesAndHolesLeak(GameTestHelper test) {
		Scene.box(test, Blocks.STONE_BRICKS, Blocks.OAK_PLANKS);
		for (Block leak : new Block[] {Blocks.AIR, Blocks.OAK_FENCE, Blocks.OAK_FENCE_GATE, Blocks.IRON_BARS}) {
			test.setBlock(new BlockPos(6, 3, 3), leak);
			test.assertFalse(room(test).enclosed, leak + " must leak");
			test.setBlock(new BlockPos(6, 3, 3), Blocks.STONE_BRICKS);
			test.assertTrue(room(test).enclosed, "closed again after " + leak);
		}
		test.succeed();
	}

	private static ServerPlayer player(GameTestHelper test, double x, double y, double z) {
		ServerPlayer player = (ServerPlayer) test.makeMockServerPlayer(GameType.SURVIVAL);
		var at = test.absoluteVec(new net.minecraft.world.phys.Vec3(x, y, z));
		player.setPos(at.x, at.y, at.z);
		return player;
	}

	private static double target(ServerPlayer player) {
		BodyModel.Surroundings s = new BodyModel.Surroundings();
		Body.look(player, s);
		return BodyModel.target(s);
	}

	@GameTest(skyAccess = true, padding = 12)
	public void heatSourcesOutdoors(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.STONE);
			ServerPlayer player = player(test, 4, 2, 4);
			test.assertTrue(target(player) < 34, "no source");
			test.setBlock(1, 2, 1, Blocks.TORCH);
			test.assertTrue(target(player) == 36, "one source");
			test.setBlock(6, 2, 1, Blocks.CAMPFIRE);
			test.assertTrue(target(player) == 37, "two sources");
			for (int x = 0; x < 8; x++) {
				test.setBlock(x, 2, 7, Blocks.TORCH);
			}
			test.assertTrue(target(player) == 37, "many torches never overheat");
			Scene.fill(test, 0, 2, 0, 7, 2, 7, Blocks.AIR);
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 12)
	public void heldTorchCountsButNotInTheInventory(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.STONE);
			ServerPlayer player = player(test, 4, 2, 4);
			player.getInventory().setItem(20, new ItemStack(Items.TORCH));
			test.assertTrue(target(player) < 34, "torch in the inventory");
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
			test.assertTrue(target(player) == 36, "torch in the off hand");
			player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
			test.assertTrue(target(player) == 36, "torch in the main hand");
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 12)
	public void oneSourceHeatsARoom(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			Scene.box(test, Blocks.STONE_BRICKS, Blocks.OAK_PLANKS);
			ServerPlayer player = player(test, 3.5, 2, 3.5);
			test.assertTrue(target(player) < 34, "cold room");
			test.setBlock(1, 2, 1, Blocks.TORCH);
			test.assertTrue(target(player) == 37, "one torch");
		});
		test.succeed();
	}

	@GameTest(skyAccess = true, padding = 12)
	public void freezingBagWorksOnlyInTheHands(GameTestHelper test) {
		Scene.at(test, Scene.MID_SUMMER, false, () -> {
			Scene.floor(test, 0, 7, 1, Blocks.STONE);
			ServerPlayer player = player(test, 4, 2, 4);
			long total = SeasonView.SERVER.total;
			ItemStack bag = new ItemStack(ModItems.FREEZING_BAG);
			player.getInventory().setItem(20, bag);
			test.assertFalse(Body.hasColdBag(player, total), "in the inventory");
			player.setItemInHand(InteractionHand.OFF_HAND, bag);
			test.assertTrue(Body.hasColdBag(player, total), "in the off hand");
			player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			player.setItemInHand(InteractionHand.MAIN_HAND, bag);
			test.assertTrue(Body.hasColdBag(player, total), "in the main hand");
			bag.getItem().inventoryTick(bag, test.getLevel(), player, null);
			test.assertTrue(Body.hasColdBag(player, total + 23999), "just before the day is over");
			test.assertFalse(Body.hasColdBag(player, total + 24000), "after one full day");
		});
		test.succeed();
	}

	private static void machine(GameTestHelper test) {
		test.setBlock(new BlockPos(3, 2, 3), Blocks.STONE);
		test.setBlock(new BlockPos(3, 3, 3), ModBlocks.HEATER);
	}

	@GameTest(maxTicks = 100)
	public void leverStartsMachine(GameTestHelper test) {
		machine(test);
		test.setBlock(new BlockPos(3, 4, 3), Blocks.LEVER.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE,
				net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
		test.pullLever(3, 4, 3);
		test.runAfterDelay(30, () -> test.assertBlockProperty(new BlockPos(3, 3, 3), MachineBlock.LIT, false));
		test.runAfterDelay(50, () -> test.assertBlockProperty(new BlockPos(3, 3, 3), MachineBlock.LIT, true));
		test.runAfterDelay(52, () -> test.pullLever(3, 4, 3));
		test.runAfterDelay(60, () -> {
			test.assertBlockProperty(new BlockPos(3, 3, 3), MachineBlock.LIT, false);
			test.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void buttonDoesNotStartMachine(GameTestHelper test) {
		machine(test);
		test.setBlock(new BlockPos(3, 3, 4), Blocks.OAK_BUTTON.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
		test.pressButton(3, 3, 4);
		test.onEachTick(() -> test.assertBlockProperty(new BlockPos(3, 3, 3), MachineBlock.LIT, false));
		test.runAfterDelay(100, test::succeed);
	}

	private static double growth(GameTestHelper test) {
		return Plants.growth(test.getLevel(), test.absolutePos(new BlockPos(3, 2, 3)), Blocks.WHEAT.defaultBlockState());
	}

	@GameTest(skyAccess = true)
	public void greenhouseNeedsGlassAndHeat(GameTestHelper test) {
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			Scene.box(test, Blocks.STONE_BRICKS, Blocks.GLASS);
			test.assertTrue(growth(test) == 0, "no heat");
			test.setBlock(1, 2, 1, Blocks.TORCH);
			test.assertTrue(growth(test) == 1, "glass roof and heat");
			Scene.fill(test, 0, 5, 0, 6, 5, 6, Blocks.OAK_PLANKS);
			test.assertTrue(growth(test) == 0, "wooden roof");
			Scene.set(Settings.GREENHOUSE_GLASS, 0);
			test.assertTrue(growth(test) == 1, "wooden roof is fine once glass is not needed");
			Scene.set(Settings.CROPS, 0);
			Scene.fill(test, 0, 5, 0, 6, 5, 6, Blocks.AIR);
			test.assertTrue(growth(test) == 1, "vanilla growth when crops are switched off");
		});
		Scene.at(test, 1.5, false, () -> test.assertTrue(growth(test) == 1.5, "spring growth"));
		test.succeed();
	}
}
