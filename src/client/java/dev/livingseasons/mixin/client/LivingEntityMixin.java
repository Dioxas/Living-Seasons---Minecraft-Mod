package dev.livingseasons.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.livingseasons.client.hud.Senses;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * Dizziness in extreme heat. Raising the strength of vanilla's own nausea is the only way to use its distortion, and
 * keeps the player's accessibility slider in charge.
 */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@Inject(method = "getEffectBlendFactor", at = @At("RETURN"), cancellable = true)
	private void livingSeasons$dizziness(Holder<MobEffect> effect, float partialTicks, CallbackInfoReturnable<Float> result) {
		if ((Object) this == Minecraft.getInstance().player && effect.is(MobEffects.NAUSEA)) {
			float dizzy = Senses.dizziness();
			if (dizzy > result.getReturnValueF()) {
				result.setReturnValue(dizzy);
			}
		}
	}
}