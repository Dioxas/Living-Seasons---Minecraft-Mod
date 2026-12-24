package dev.livingseasons.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.livingseasons.client.render.GrassTint;
import net.minecraft.world.level.biome.Biome;

/** Seasonal grass colour. Every renderer asks the biome, and there is no event for its answer. */
@Mixin(Biome.class)
abstract class BiomeMixin {
	@Inject(method = "getGrassColor", at = @At("RETURN"), cancellable = true)
	private void livingSeasons$tintGrass(double x, double z, CallbackInfoReturnable<Integer> result) {
		result.setReturnValue(GrassTint.apply((Biome) (Object) this, result.getReturnValueI()));
	}
}