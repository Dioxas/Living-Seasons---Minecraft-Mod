package dev.livingseasons.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.livingseasons.world.Animals;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The season decides how soon animals can breed again, and spring sometimes brings twins. */
@Mixin(Animal.class)
public class AnimalMixin {
	@ModifyArg(method = "finalizeSpawnChildFromBreeding", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Animal;setAge(I)V"))
	private int livingSeasons$rest(int ticks) {
		double speed = Animals.breeding(((Animal) (Object) this).level());
		return speed <= 0 ? ticks : (int) Math.clamp(ticks / speed, 1, Integer.MAX_VALUE / 2);
	}

	@ModifyReturnValue(method = "canFallInLove", at = @At("RETURN"))
	private boolean livingSeasons$season(boolean can) {
		return can && Animals.breeding(((Animal) (Object) this).level()) > 0;
	}

	@Inject(method = "spawnChildFromBreeding", at = @At("TAIL"))
	private void livingSeasons$twins(ServerLevel level, Animal partner, CallbackInfo info) {
		Animal self = (Animal) (Object) this;
		if (!Animals.isBornYoung(level, level.getRandom())) {
			return;
		}
		AgeableMob twin = self.getBreedOffspring(level, partner);
		if (twin != null) {
			twin.setBaby(true);
			twin.snapTo(self.getX(), self.getY(), self.getZ(), 0, 0);
			level.addFreshEntityWithPassengers(twin);
		}
	}
}
