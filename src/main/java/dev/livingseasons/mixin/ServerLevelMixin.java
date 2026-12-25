package dev.livingseasons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.livingseasons.season.Climate;
import dev.livingseasons.world.Plants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Changes what vanilla's chunk tick does with crops and precipitation. There is no event for either. */
@Mixin(ServerLevel.class)
public class ServerLevelMixin {
	/** Crops of any mod grow faster or slower with the season, simply by getting more or fewer random ticks. */
	@WrapOperation(method = "tickChunk", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;randomTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
	private void livingSeasons$growth(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> original) {
		boolean crop = Plants.isSeasonal(level, state);
		if (!crop && !Plants.usesSoil(level, state)) {
			original.call(state, level, pos, random);
			return;
		}
		double times = crop ? Plants.growth(level, pos, state) : Plants.soil(level, pos);
		for (; times > 0; times--) {
			if (times < 1 && random.nextDouble() >= times) {
				return;
			}
			original.call(state, level, pos, random);
			BlockState now = level.getBlockState(pos);
			if (!now.is(state.getBlock())) {
				return;
			}
			state = now;
		}
	}

	/** Cauldrons fill with rain or snow by season. */
	@WrapOperation(method = "tickPrecipitation", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation livingSeasons$precipitation(Biome biome, BlockPos pos, int seaLevel, Operation<Biome.Precipitation> original) {
		ServerLevel level = (ServerLevel) (Object) this;
		return Climate.precipitation(level, level.getBiome(pos), pos, original.call(biome, pos, seaLevel));
	}
}
