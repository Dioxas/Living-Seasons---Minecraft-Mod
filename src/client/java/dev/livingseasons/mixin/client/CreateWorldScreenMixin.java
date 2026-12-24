package dev.livingseasons.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.livingseasons.client.screen.ScreenHooks;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;

/** Hands the chosen settings to the world that is about to start. There is no event for the creation of a world. */
@Mixin(CreateWorldScreen.class)
abstract class CreateWorldScreenMixin {
	@Inject(method = "onCreate", at = @At("HEAD"))
	private void livingSeasons$keepSettings(CallbackInfo info) {
		ScreenHooks.create((CreateWorldScreen) (Object) this);
	}
}