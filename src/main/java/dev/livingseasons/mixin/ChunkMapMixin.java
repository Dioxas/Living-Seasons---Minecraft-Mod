package dev.livingseasons.mixin;

import java.util.concurrent.CompletableFuture;

import dev.livingseasons.world.CatchUp;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps a chunk back until it shows today's season, the same way vanilla waits for its light. Without this, players see
 * new land appear bare and turn white a moment later. Fabric API has no event before a chunk is sent.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkMapMixin {
	@Shadow
	@Final
	private ServerLevel level;

	@Unique
	private boolean livingSeasons$released;

	@Shadow
	private void onChunkReadyToSend(ChunkHolder holder, LevelChunk chunk) {
		throw new AssertionError();
	}

	@Inject(method = "onChunkReadyToSend", at = @At("HEAD"), cancellable = true)
	private void livingSeasons$finishFirst(ChunkHolder holder, LevelChunk chunk, CallbackInfo info) {
		CompletableFuture<Void> finished = livingSeasons$released ? null : CatchUp.hold(level, chunk);
		if (finished == null) {
			return;
		}
		info.cancel();
		holder.addSendDependency(finished);
		// Its light may have become a second thing to wait for in the meantime.
		finished.thenRun(() -> holder.getSendSyncFuture().thenRunAsync(() -> livingSeasons$release(holder, chunk), level.getServer()));
	}

	@Unique
	private void livingSeasons$release(ChunkHolder holder, LevelChunk chunk) {
		if (holder.getChunkToSend() != chunk) {
			return;
		}
		livingSeasons$released = true;
		try {
			onChunkReadyToSend(holder, chunk);
		} finally {
			livingSeasons$released = false;
		}
	}
}
