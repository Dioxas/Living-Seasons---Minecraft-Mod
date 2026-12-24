package dev.livingseasons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.livingseasons.world.Animals;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** More animals appear in spring and fewer in winter. Mob caps still apply. */
@Mixin(NaturalSpawner.class)
public class NaturalSpawnerMixin {
	@WrapOperation(method = "spawnForChunk", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/NaturalSpawner;spawnCategoryForChunk(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V"))
	private static void livingSeasons$animals(MobCategory category, ServerLevel level, LevelChunk chunk, NaturalSpawner.SpawnPredicate test,
			NaturalSpawner.AfterSpawnCallback callback, Operation<Void> original) {
		double times = category == MobCategory.CREATURE ? Animals.spawns(level) : 1;
		for (; times > 0; times--) {
			if (times < 1 && level.getRandom().nextDouble() >= times) {
				return;
			}
			original.call(category, level, chunk, test, callback);
		}
	}
}
