package dev.livingseasons.net;

import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.WorldSettings;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class Net {
	private Net() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(SeasonPayload.TYPE, SeasonPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SettingsPayload.TYPE, SettingsPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SettingsPayload.TYPE, SettingsPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SettingsPayload.TYPE, (payload, context) -> WorldSettings.receive(context.player(), payload));
		ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> {
			WorldSettings.sendTo(listener.getPlayer());
			sender.sendPacket(SeasonPayload.of(SeasonView.SERVER));
		});
	}
}