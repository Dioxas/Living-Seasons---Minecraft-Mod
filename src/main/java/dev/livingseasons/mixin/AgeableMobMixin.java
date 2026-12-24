package dev.livingseasons.mixin;

import dev.livingseasons.world.Animals;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** More animals spawn as babies in spring. */
@Mixin(AgeableMob.class)
public class AgeableMobMixin {
	@Inject(method = "finalizeSpawn", at = @At("TAIL"))
	private void livingSeasons$babies(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, SpawnGroupData group,
			CallbackInfoReturnable<SpawnGroupData> info) {
		AgeableMob mob = (AgeableMob) (Object) this;
		if (reason == EntitySpawnReason.NATURAL && mob instanceof Animal && Animals.isBornYoung(level.getLevel(), level.getRandom())) {
			mob.setBaby(true);
		}
	}
}
