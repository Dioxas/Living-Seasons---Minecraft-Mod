package dev.livingseasons.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.livingseasons.client.ClientSeason;
import net.minecraft.client.renderer.entity.RabbitRenderer;
import net.minecraft.client.renderer.entity.state.RabbitRenderState;
import net.minecraft.world.entity.animal.rabbit.Rabbit;

/** White winter coat. Only the picture changes; the rabbit keeps its real colour, which no event allows. */
@Mixin(RabbitRenderer.class)
abstract class RabbitRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/animal/rabbit/Rabbit;Lnet/minecraft/client/renderer/entity/state/RabbitRenderState;F)V", at = @At("TAIL"))
	private void livingSeasons$whiteCoat(Rabbit rabbit, RabbitRenderState state, float partialTicks, CallbackInfo info) {
		if (state.variant != Rabbit.Variant.EVIL && ClientSeason.hasWhiteCoat(rabbit)) {
			state.variant = Rabbit.Variant.WHITE;
		}
	}
}