package dev.livingseasons.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.livingseasons.world.Animals;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Bees stay in the hive in the cold and bring more honey in spring. */
@Mixin(BeehiveBlockEntity.class)
public class BeehiveBlockEntityMixin {
	@Inject(method = "releaseOccupant", at = @At("HEAD"), cancellable = true)
	private static void livingSeasons$stay(Level level, BlockPos pos, BlockState state, BeehiveBlockEntity.Occupant bee, List<Entity> spawned,
			BeehiveBlockEntity.BeeReleaseStatus status, BlockPos flower, CallbackInfoReturnable<Boolean> info) {
		if (status != BeehiveBlockEntity.BeeReleaseStatus.EMERGENCY && Animals.beesStayHome(level, pos)) {
			info.setReturnValue(false);
		}
	}

	/** Vanilla gives two levels of honey instead of one when this roll is 0. */
	@ModifyExpressionValue(method = "releaseOccupant", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I", ordinal = 0))
	private static int livingSeasons$honey(int roll, @Local(argsOnly = true) Level level) {
		return Animals.bringsMoreHoney(level, level.getRandom()) ? 0 : roll;
	}
}
