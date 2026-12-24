package dev.livingseasons.world;

import dev.livingseasons.item.WaterFlaskItem;
import dev.livingseasons.registry.ModItems;
import dev.livingseasons.settings.Settings;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;

/** Recipes, items and animals. */
public class ItemTests {
	private static Item craft(GameTestHelper test, int width, Item... items) {
		CraftingInput input = CraftingInput.of(width, items.length / width, List.of(items).stream().map(ItemStack::new).toList());
		return test.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, test.getLevel())
				.map(recipe -> recipe.value().assemble(input).getItem()).orElse(Items.AIR);
	}

	@GameTest
	public void recipes(GameTestHelper test) {
		Item iron = Items.IRON_BLOCK;
		Item none = Items.AIR;
		Item[] cooler = {iron, iron, iron, Items.ICE, Items.ICE, Items.ICE, iron, iron, iron};
		test.assertValueEqual(craft(test, 3, cooler), ModItems.COOLER, "cooler");
		test.assertValueEqual(craft(test, 3, iron, iron, iron, Items.NETHERRACK, Items.FLINT_AND_STEEL, Items.NETHERRACK, iron, iron, iron), ModItems.HEATER, "heater");
		test.assertValueEqual(craft(test, 3, none, Items.STRING, none, Items.LEATHER, Items.ICE, Items.LEATHER, none, Items.LEATHER, none), ModItems.FREEZING_BAG, "bag");
		test.assertValueEqual(craft(test, 3, Items.WHEAT, Items.WHEAT, Items.WHEAT, Items.WHEAT, none, Items.WHEAT), ModItems.STRAW_HAT, "hat");
		test.assertValueEqual(craft(test, 2, Items.LEATHER, Items.GLASS_BOTTLE), ModItems.WATER_FLASK, "flask");
		Item paper = Items.PAPER;
		test.assertValueEqual(craft(test, 3, Items.STRING, BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("red_dye")), Items.STRING, paper, paper, paper, paper, paper, paper), ModItems.SEASON_CALENDAR, "calendar");
		Scene.at(test, 0, false, () -> {
			Scene.set(Settings.COOLER, 0);
			test.assertValueEqual(craft(test, 3, cooler), none, "switched-off cooler");
		});
		test.assertValueEqual(craft(test, 3, cooler), ModItems.COOLER, "cooler again");
		test.succeed();
	}

	@GameTest
	public void flaskHoldsFourSips(GameTestHelper test) {
		ItemStack flask = new ItemStack(ModItems.WATER_FLASK);
		var pig = test.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(3, 2, 3));
		test.assertValueEqual(WaterFlaskItem.sips(flask), 0, "sips of a new flask");
		WaterFlaskItem.setSips(flask, Settings.FLASK_SIPS.whole());
		for (int left = 3; left >= 0; left--) {
			flask.finishUsingItem(test.getLevel(), pig);
			test.assertValueEqual(WaterFlaskItem.sips(flask), left, "sips");
		}
		test.killAllEntities();
		test.succeed();
	}

	@GameTest(skyAccess = true)
	public void frogsSleepInWinter(GameTestHelper test) {
		Scene.floor(test, 0, 7, 1, Blocks.STONE);
		var frog = test.spawn(EntityTypes.FROG, new BlockPos(3, 2, 3));
		var bear = test.spawn(EntityTypes.POLAR_BEAR, new BlockPos(5, 2, 5));
		Scene.at(test, Scene.MID_WINTER, false, () -> {
			test.assertTrue(Animals.isDormant(frog), "frog in winter");
			test.assertFalse(Animals.isDormant(bear), "polar bears stay active");
			test.assertTrue(Animals.beesStayHome(test.getLevel(), test.absolutePos(BlockPos.ZERO)), "bees in winter");
			Scene.set(Settings.HIBERNATION, 0);
			test.assertFalse(Animals.isDormant(frog), "switched off");
		});
		Scene.at(test, Scene.MID_SPRING, false, () -> {
			test.assertFalse(Animals.isDormant(frog), "frog in spring");
			test.assertTrue(Animals.breeding(test.getLevel()) == 2, "breeding in spring");
			test.assertFalse(Animals.beesStayHome(test.getLevel(), test.absolutePos(BlockPos.ZERO)), "bees in spring");
		});
		test.killAllEntities();
		test.succeed();
	}
}
