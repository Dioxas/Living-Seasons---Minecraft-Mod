package dev.livingseasons.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SpreadingSnowyBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Grass survives under deep snow. Vanilla only allows one layer, which would turn every meadow to dirt each winter. */
@Mixin(SpreadingSnowyBlock.class)
public class SpreadingSnowyBlockMixin {
	@ModifyReturnValue(method = "canStayAlive", at = @At("RETURN"))
	private static boolean livingSeasons$underSnow(boolean alive, BlockState state, LevelReader level, BlockPos pos) {
		return alive || level.getBlockState(pos.above()).is(Blocks.SNOW);
	}
}
