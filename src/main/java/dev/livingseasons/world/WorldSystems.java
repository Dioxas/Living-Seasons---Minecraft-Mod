package dev.livingseasons.world;

import dev.livingseasons.body.Body;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.UUID;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;

/** The central scheduler: runs every queue after the vanilla tick, inside one shared time budget. */
public final class WorldSystems {
	private static final int FORGET_STEPS = 8192;
	private static final Long2IntOpenHashMap STEPS = new Long2IntOpenHashMap();
	private static final Object2LongOpenHashMap<UUID> LAST_COLUMN = new Object2LongOpenHashMap<>();

	private WorldSystems() {
	}

	public static void register() {
		ServerTickEvents.START_SERVER_TICK.register(server -> Work.beginTick());
		ServerTickEvents.END_SERVER_TICK.register(WorldSystems::tick);
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			CatchUp.loaded(level, chunk);
			Turns.loaded(level, chunk);
		});
		ServerChunkEvents.CHUNK_UNLOAD.register(Turns::unloaded);
		ServerChunkEvents.CHUNK_UNLOAD.register(Surroundings::unloaded);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> clear());
		CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> {
			if (!client) {
				settingsChanged();
			}
		});
	}

	/** Forgets everything that belongs to one running world. */
	public static void clear() {
		settingsChanged();
		Avalanches.clear();
		Piles.clear();
		Meltwater.clear();
		Roofs.clear();
		Wildfire.clear();
		WindField.clear();
		CatchUp.clear();
		Turns.clear();
		STEPS.clear();
		LAST_COLUMN.clear();
		Work.resetStatistics();
	}

	/** Cached answers may no longer be right. */
	public static void settingsChanged() {
		Rooms.clear();
		HeatSources.clear();
		CatchUp.forgetCurves();
		Surroundings.clear();
	}

	private static void tick(MinecraftServer server) {
		ServerLevel level = server.overworld();
		// Avalanches get first turn, so a slide never stalls half way while chunks catch up.
		Avalanches.tick(level);
		Roofs.tick(level);
		Meltwater.tick(level);
		CatchUp.tick(level);
		Turns.tick(level);
		Rooms.tick(level.getGameTime());
		for (ServerPlayer player : level.players()) {
			trail(level, player);
		}
		Body.tick(server);
		Work.endTick();
	}

	/** Players wear the snow down where they walk. The path refills on its own while it snows. */
	private static void trail(ServerLevel level, ServerPlayer player) {
		if (!Settings.SNOW_PATHS.on() || player.isSpectator() || !player.onGround()) {
			return;
		}
		int x = player.getBlockX();
		int z = player.getBlockZ();
		long column = BlockPos.asLong(x, 0, z);
		if (LAST_COLUMN.put(player.getUUID(), column) == column) {
			return;
		}
		LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
		if (chunk == null || SnowCover.loose(chunk, x, z, 1) == 0
				|| Math.abs(SnowCover.surface(chunk, x, z, new BlockPos.MutableBlockPos()) / 8.0 - player.getY()) > 1.5) {
			return;
		}
		if (STEPS.size() > FORGET_STEPS) {
			STEPS.clear();
		}
		if (STEPS.addTo(column, 1) + 1 >= Settings.SNOW_PATH_STEPS.whole()) {
			STEPS.remove(column);
			SnowCover.remove(level, chunk, x, z, 1);
		}
	}
}
