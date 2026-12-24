package dev.livingseasons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.livingseasons.season.Climate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Rain or snow by season. Biomes do not know the level or the date, so the answer is replaced where the level asks. */
@Mixin(Level.class)
public class LevelMixin {
	@WrapOperation(method = "precipitationAt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation livingSeasons$precipitation(Biome biome, BlockPos pos, int seaLevel, Operation<Biome.Precipitation> original) {
		Level level = (Level) (Object) this;
		return Climate.precipitation(level, level.getBiome(pos), pos, original.call(biome, pos, seaLevel));
	}
}