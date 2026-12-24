package dev.livingseasons.client;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.JsonObject;

import dev.livingseasons.client.render.Meshes;
import dev.livingseasons.net.SettingsPayload;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.SettingValues;
import dev.livingseasons.settings.Settings;
import dev.livingseasons.settings.SettingsFile;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** The player's own settings, and the client's side of the world's settings. */
public final class ClientSettings {
	private static JsonObject unknown = new JsonObject();
	private static boolean mayEdit;

	private ClientSettings() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("living_seasons-client.json");
	}

	static void load() {
		SettingsFile.Loaded loaded = SettingsFile.read(file());
		unknown = loaded.unknown();
		for (Setting setting : Settings.all()) {
			if (setting.isClient()) {
				Settings.ACTIVE.set(setting, loaded.values().get(setting));
			}
		}
		save();
	}

	private static void save() {
		SettingsFile.save(file(), Settings.ACTIVE, unknown, Setting::isClient);
	}

	/** The server's settings have arrived. In single player they are already in place. */
	static void receive(SettingsPayload payload) {
		mayEdit = payload.mayEdit();
		if (!Minecraft.getInstance().hasSingleplayerServer()) {
			payload.applyTo(Settings.ACTIVE);
		}
		SeasonView.CLIENT.refresh();
		Meshes.refresh();
	}

	static void disconnected() {
		mayEdit = false;
		if (!Minecraft.getInstance().hasSingleplayerServer()) {
			for (Setting setting : Settings.all()) {
				if (!setting.isClient()) {
					Settings.ACTIVE.set(setting, setting.defaultValue);
				}
			}
		}
	}

	/** Whether this player may change the settings of the world they are in. */
	public static boolean mayEditWorld() {
		return mayEdit && ClientPlayNetworking.canSend(SettingsPayload.TYPE);
	}

	/** Puts the player's own values into force and saves them. */
	public static void applyOwn(SettingValues edited) {
		boolean changed = false;
		for (Setting setting : Settings.all()) {
			if (setting.isClient()) {
				changed |= Settings.ACTIVE.set(setting, edited.get(setting));
			}
		}
		if (changed) {
			save();
			Meshes.refresh();
		}
	}

	/** Puts edited values into force: the player's own at once, the world's through the server, which checks them again. */
	public static void apply(SettingValues edited) {
		applyOwn(edited);
		Map<String, Double> changed = new LinkedHashMap<>();
		for (Setting setting : Settings.all()) {
			if (!setting.isClient() && edited.get(setting) != Settings.ACTIVE.get(setting)) {
				changed.put(setting.id, edited.get(setting));
			}
		}
		if (!changed.isEmpty() && mayEditWorld()) {
			ClientPlayNetworking.send(new SettingsPayload(true, changed));
		}
	}
}
