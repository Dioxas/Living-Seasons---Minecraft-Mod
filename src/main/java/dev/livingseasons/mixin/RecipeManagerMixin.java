package dev.livingseasons.mixin;

import dev.livingseasons.registry.ModItems;
import java.util.Optional;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An item that is switched off cannot be crafted. The recipe itself stays as it is. */
@Mixin(RecipeManager.class)
public class RecipeManagerMixin {
	@Inject(method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/crafting/RecipeHolder;)Ljava/util/Optional;", at = @At("RETURN"), cancellable = true)
	private void livingSeasons$switchedOff(RecipeType<?> type, RecipeInput input, Level level, RecipeHolder<?> hint, CallbackInfoReturnable<Optional<RecipeHolder<?>>> info) {
		hide(input, info);
	}

	@Inject(method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;", at = @At("RETURN"), cancellable = true)
	private void livingSeasons$switchedOff(RecipeType<?> type, RecipeInput input, Level level, CallbackInfoReturnable<Optional<RecipeHolder<?>>> info) {
		hide(input, info);
	}

	@Unique
	private static void hide(RecipeInput input, CallbackInfoReturnable<Optional<RecipeHolder<?>>> info) {
		info.getReturnValue().ifPresent(found -> {
			if (found.id().identifier().getNamespace().equals("living_seasons") && found.value() instanceof CraftingRecipe recipe
					&& input instanceof CraftingInput crafting && ModItems.isDisabled(recipe.assemble(crafting))) {
				info.setReturnValue(Optional.empty());
			}
		});
	}
}
