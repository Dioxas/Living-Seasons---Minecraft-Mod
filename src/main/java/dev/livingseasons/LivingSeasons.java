package dev.livingseasons;

import dev.livingseasons.body.Body;
import dev.livingseasons.command.SeasonsCommand;
import dev.livingseasons.net.Net;
import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.registry.ModItems;
import dev.livingseasons.registry.ModParticles;
import dev.livingseasons.registry.ModSounds;
import dev.livingseasons.season.SeasonServer;
import dev.livingseasons.settings.WorldSettings;
import dev.livingseasons.world.Tracked;
import dev.livingseasons.world.WorldSystems;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LivingSeasons implements ModInitializer {
	public static final String MOD_ID = "living_seasons";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModSounds.register();
		ModParticles.register();
		ModBlocks.register();
		ModItems.register();
		Tracked.register();
		Body.register();
		WorldSettings.register();
		Net.register();
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> SeasonsCommand.register(dispatcher));
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			WorldSettings.load(server);
			SeasonServer.start(server);
		});
		ServerTickEvents.START_SERVER_TICK.register(SeasonServer::tick);
		WorldSystems.register();
		ServerTickEvents.END_SERVER_TICK.register(WorldSettings::tick);
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
