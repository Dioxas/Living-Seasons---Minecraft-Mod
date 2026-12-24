package dev.livingseasons.mixin;

import dev.livingseasons.world.Edits;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tells the mod about every block change, so rooms, wind and tracked snow stay correct. There is no event for this. */
@Mixin(LevelChunk.class)
public class LevelChunkMixin {
	@Shadow
	@Final
	private Level level;

	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void livingSeasons$changed(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> info) {
		if (info.getReturnValue() != null && level instanceof ServerLevel server) {
			Edits.changed(server, (LevelChunk) (Object) this, pos, info.getReturnValue(), state);
		}
	}
}
