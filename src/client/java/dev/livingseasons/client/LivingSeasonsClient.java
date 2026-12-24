package dev.livingseasons.client;

import dev.livingseasons.LivingSeasons;
import dev.livingseasons.client.hud.Senses;
import dev.livingseasons.client.hud.Thermometer;
import dev.livingseasons.client.particle.Ambience;
import dev.livingseasons.client.render.LeafModel;
import dev.livingseasons.client.render.LeafTint;
import dev.livingseasons.client.render.Meshes;
import dev.livingseasons.client.render.PileModel;
import dev.livingseasons.client.screen.ScreenHooks;
import dev.livingseasons.net.SeasonPayload;
import dev.livingseasons.net.SettingsPayload;
import dev.livingseasons.season.SeasonView;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.LeavesBlock;

public final class LivingSeasonsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientSettings.load();
		ItemProperties.register();
		LeafTint.register();
		Meshes.register();
		Ambience.register();
		ScreenHooks.register();
		ModelLoadingPlugin.register(plugin -> plugin.modifyBlockModelAfterBake().register(ModelModifier.WRAP_PHASE, (model, context) -> {
			if (context.state().getBlock() instanceof LeavesBlock) {
				return new LeafModel(model, context.state(), context.baker());
			}
			Identifier pile = PileModel.nameOf(context.state());
			return pile == null ? model : new PileModel(model, pile, context.baker());
		}));
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, LivingSeasons.id("senses"), Senses::draw);
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, LivingSeasons.id("thermometer"), Thermometer::draw);
		ClientPlayNetworking.registerGlobalReceiver(SeasonPayload.TYPE, (payload, context) -> payload.applyTo(SeasonView.CLIENT));
		ClientPlayNetworking.registerGlobalReceiver(SettingsPayload.TYPE, (payload, context) -> ClientSettings.receive(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(ClientSettings::disconnected));
		ClientTickEvents.END_CLIENT_TICK.register(ClientSeason::tick);
		LevelExtractionEvents.END_EXTRACTION.register(context -> Meshes.frame(Minecraft.getInstance()));
	}
}