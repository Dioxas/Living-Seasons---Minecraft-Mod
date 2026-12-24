package dev.livingseasons.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.livingseasons.client.ClientSeason;
import net.minecraft.client.renderer.entity.FoxRenderer;
import net.minecraft.client.renderer.entity.state.FoxRenderState;
import net.minecraft.world.entity.animal.fox.Fox;

/** White winter coat. Only the picture changes; the fox keeps its real colour, which no event allows. */
@Mixin(FoxRenderer.class)
abstract class FoxRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/animal/fox/Fox;Lnet/minecraft/client/renderer/entity/state/FoxRenderState;F)V", at = @At("TAIL"))
	private void livingSeasons$whiteCoat(Fox fox, FoxRenderState state, float partialTicks, CallbackInfo info) {
		if (ClientSeason.hasWhiteCoat(fox)) {
			state.variant = Fox.Variant.SNOW;
		}
	}
}