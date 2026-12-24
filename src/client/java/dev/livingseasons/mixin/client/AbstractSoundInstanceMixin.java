package dev.livingseasons.mixin.client;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.livingseasons.LivingSeasons;
import dev.livingseasons.settings.Settings;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.resources.Identifier;

/** One volume for all sounds of the mod, including those the server plays. Vanilla only has volumes per sound source. */
@Mixin(AbstractSoundInstance.class)
abstract class AbstractSoundInstanceMixin {
	@Shadow
	@Final
	protected Identifier identifier;

	@Inject(method = "getVolume", at = @At("RETURN"), cancellable = true)
	private void livingSeasons$ownVolume(CallbackInfoReturnable<Float> result) {
		if (identifier.getNamespace().equals(LivingSeasons.MOD_ID)) {
			result.setReturnValue(result.getReturnValueF() * (float) (Settings.SOUND_VOLUME.get() / 100));
		}
	}
}