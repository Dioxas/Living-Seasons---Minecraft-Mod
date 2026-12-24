package dev.livingseasons.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.livingseasons.world.Wildfire;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Seasonal fire: scales vanilla's own chances and lets dry grass burn. With wildfires off nothing changes. */
@Mixin(FireBlock.class)
public class FireBlockMixin {
	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;canSurvive(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"))
	private void livingSeasons$wildfire(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo info) {
		Wildfire.burn(level, pos, random);
	}

	@ModifyReturnValue(method = "getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I", at = @At("RETURN"))
	private int livingSeasons$igniteOdds(int odds, LevelReader level, BlockPos pos) {
		if (odds == 0) {
			return 0;
		}
		// Vanilla adds a constant to these odds, so the constant is scaled along with them.
		double spread = Wildfire.spread(level, pos);
		return spread == 1 ? odds : Math.max(0, (int) Math.round((odds + 50) * spread) - 50);
	}

	@ModifyVariable(method = "checkBurnOut", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private int livingSeasons$burnOut(int chance, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos) {
		double spread = Wildfire.spread(level, pos);
		return spread == 1 ? chance : spread <= 0 ? Integer.MAX_VALUE : Math.max(1, (int) (chance / spread));
	}
}
