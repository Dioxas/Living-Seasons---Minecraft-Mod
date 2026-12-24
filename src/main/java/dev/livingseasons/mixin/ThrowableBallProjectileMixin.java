package dev.livingseasons.mixin;

import dev.livingseasons.world.Avalanches;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableBallProjectile;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A snowball may leave a layer of snow where it lands. Snowball inherits onHit from this class. */
@Mixin(ThrowableBallProjectile.class)
public class ThrowableBallProjectileMixin {
	@Inject(method = "onHit", at = @At("HEAD"))
	private void livingSeasons$snowball(HitResult hit, CallbackInfo info) {
		if ((Object) this instanceof Snowball ball && ball.level() instanceof ServerLevel level) {
			Avalanches.snowball(level, hit);
		}
	}
}
