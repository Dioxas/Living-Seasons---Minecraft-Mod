package dev.livingseasons.mixin;

import dev.livingseasons.world.Animals;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hibernating animals stop thinking and moving on their own until it gets warmer. */
@Mixin(Mob.class)
public class MobMixin {
	@Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
	private void livingSeasons$hibernate(CallbackInfo info) {
		Mob self = (Mob) (Object) this;
		if (Animals.isDormant(self)) {
			self.setZza(0);
			self.setXxa(0);
			self.setJumping(false);
			info.cancel();
		}
	}
}
