package dev.livingseasons.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.livingseasons.client.particle.Ambience;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FallingParticlesLeavesBlock;

/** Bare trees must not drop vanilla's green leaves, and turned ones drop the mod's own. There is no event for this. */
@Mixin(FallingParticlesLeavesBlock.class)
abstract class FallingParticlesLeavesBlockMixin {
	@Inject(method = "makeFallingLeavesParticles", at = @At("HEAD"), cancellable = true)
	private void livingSeasons$noLeavesFromBareTrees(Level level, BlockPos pos, RandomSource random, CallbackInfo info) {
		if (Ambience.replacesVanillaLeaves(level.getBlockState(pos), pos)) {
			info.cancel();
		}
	}
}