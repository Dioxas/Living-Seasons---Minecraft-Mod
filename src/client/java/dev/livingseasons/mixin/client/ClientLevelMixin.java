package dev.livingseasons.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import dev.livingseasons.season.Climate;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;

/** Rain and snow are drawn from a method of the client's own, which LevelMixin does not reach. */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
	@WrapOperation(method = "getPrecipitationAt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation livingSeasons$precipitation(Biome biome, BlockPos pos, int seaLevel, Operation<Biome.Precipitation> original) {
		ClientLevel level = (ClientLevel) (Object) this;
		return Climate.precipitation(level, level.getBiome(pos), pos, original.call(biome, pos, seaLevel));
	}
}