package dev.livingseasons.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.livingseasons.client.screen.ScreenHooks;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.tabs.GridLayoutTab;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;

/** Adds the mod's buttons to the "More" tab of the world creation screen, whose widgets no event can reach. */
@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$MoreTab")
abstract class CreateWorldMoreTabMixin extends GridLayoutTab {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void livingSeasons$addButtons(CreateWorldScreen screen, CallbackInfo info) {
		int row = 3;
		for (AbstractWidget widget : ScreenHooks.forNewWorld(screen)) {
			layout.addChild(widget, row++, 0);
		}
	}
}