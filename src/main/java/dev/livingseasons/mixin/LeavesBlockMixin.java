package dev.livingseasons.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.livingseasons.world.Canopy;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** In a tree that is half bare, leaves cut off from the trunk must not decay: their neighbours grow back in spring. */
@Mixin(LeavesBlock.class)
public class LeavesBlockMixin {
	@ModifyReturnValue(method = "updateDistance", at = @At("RETURN"))
	private static BlockState livingSeasons$wait(BlockState updated, BlockState state, LevelAccessor level, BlockPos pos) {
		if (updated.getValue(LeavesBlock.DISTANCE) == LeavesBlock.DECAY_DISTANCE && !updated.getValue(LeavesBlock.PERSISTENT)
				&& level instanceof Level world && Canopy.keepsAlive(world, pos)) {
			return updated.setValue(LeavesBlock.DISTANCE, LeavesBlock.DECAY_DISTANCE - 1);
		}
		return updated;
	}
}