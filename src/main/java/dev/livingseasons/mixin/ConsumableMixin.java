package dev.livingseasons.mixin;

import dev.livingseasons.body.Body;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Drinking a plain water bottle cools the player a little. There is no event for finishing a drink. */
@Mixin(Consumable.class)
public class ConsumableMixin {
	@Inject(method = "onConsume", at = @At("HEAD"))
	private void livingSeasons$water(Level level, LivingEntity user, ItemStack stack, CallbackInfoReturnable<ItemStack> info) {
		if (user instanceof ServerPlayer player && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)) {
			Body.cool(player, Settings.BOTTLE_COOLING.get());
		}
	}
}
