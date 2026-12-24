package dev.livingseasons.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.livingseasons.world.Drought;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FarmlandBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** In a drought water only reaches farmland close to it. Vanilla has the distance hardcoded. */
@Mixin(FarmlandBlock.class)
public class FarmlandBlockMixin {
	@ModifyReturnValue(method = "isNearWater", at = @At("RETURN"))
	private static boolean livingSeasons$drought(boolean near, LevelReader level, BlockPos pos) {
		return Drought.reachesFarmland(level, pos, near);
	}
}
