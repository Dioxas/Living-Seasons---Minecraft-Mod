package dev.livingseasons.settings;

import com.google.gson.JsonObject;
import dev.livingseasons.LivingSeasons;
import dev.livingseasons.net.SettingsPayload;
import dev.livingseasons.season.SeasonServer;
import dev.livingseasons.world.WorldSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelResource;

/** The gameplay settings of the running world: loading, saving, live changes, sync and the four game rules. */
public final class WorldSettings {
	private static final String FILE = "living_seasons.json";

	public static final GameRule<Boolean> WILDFIRES = rule("wildfires", Settings.WILDFIRES);
	public static final GameRule<Boolean> ROOF_COLLAPSE = rule("roof_collapse", Settings.ROOFS);
	public static final GameRule<Boolean> BODY_TEMPERATURE = rule("body_temperature", Settings.BODY);
	public static final GameRule<Boolean> AVALANCHES = rule("avalanches", Settings.AVALANCHES);
	/** Each rule and the switch it is a second handle for. */
	public static final Map<GameRule<Boolean>, Setting> RULES = Map.of(WILDFIRES, Settings.WILDFIRES, ROOF_COLLAPSE, Settings.ROOFS,
			BODY_TEMPERATURE, Settings.BODY, AVALANCHES, Settings.AVALANCHES);

	/** Values picked on the world creation screen, used once by the next world that starts without a file. */
	private static volatile SettingValues pending;
	private static JsonObject unknown = new JsonObject();
	private static boolean dirty;
	private static boolean applyingRules;

	private WorldSettings() {
	}

	private static GameRule<Boolean> rule(String name, Setting setting) {
		return GameRuleBuilder.forBoolean(setting.defaultValue != 0).category(GameRuleCategory.MISC).buildAndRegister(LivingSeasons.id(name));
	}

	public static void register() {
		RULES.forEach((rule, setting) -> GameRuleEvents.changeCallback(rule).register((value, server) -> {
			if (!applyingRules) {
				set(server, setting, value ? 1 : 0);
			}
		}));
	}

	public static Path newWorldDefaults() {
		return FabricLoader.getInstance().getConfigDir().resolve("living_seasons-new-worlds.json");
	}

	public static void setPending(SettingValues values) {
		pending = values;
	}

	private static Path file(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).resolve(FILE);
	}

	public static void load(MinecraftServer server) {
		Path path = file(server);
		SettingValues chosen = pending;
		pending = null;
		SettingValues values;
		boolean fresh = !Files.exists(path);
		if (!fresh) {
			SettingsFile.Loaded loaded = SettingsFile.read(path);
			values = loaded.values();
			unknown = loaded.unknown();
		} else {
			values = chosen != null ? chosen : SettingsFile.read(newWorldDefaults()).values();
			unknown = new JsonObject();
			if (chosen != null) {
				// The creation screen keeps the rules in step, and the player may have changed them in the rules list last.
				RULES.forEach((rule, setting) -> values.set(setting, rules(server).get(rule) ? 1 : 0));
			}
		}
		for (Setting setting : Settings.all()) {
			if (!setting.isClient()) {
				Settings.ACTIVE.set(setting, values.get(setting));
			}
		}
		pushRules(server);
		dirty = true;
	}

	private static GameRules rules(MinecraftServer server) {
		return server.getGameRules();
	}

	/** Game rules are only ever a view of the settings. */
	private static void pushRules(MinecraftServer server) {
		applyingRules = true;
		try {
			RULES.forEach((rule, setting) -> {
				if (rules(server).get(rule) != setting.on()) {
					rules(server).set(rule, setting.on(), server);
				}
			});
		} finally {
			applyingRules = false;
		}
	}

	public static void set(MinecraftServer server, Setting setting, double value) {
		edit(server, values -> values.set(setting, value));
	}

	/** Changes any number of gameplay values at once. The clients and the file follow at the end of the tick. */
	public static void edit(MinecraftServer server, Consumer<SettingValues> change) {
		SettingValues copy = Settings.ACTIVE.copy();
		change.accept(copy);
		boolean changed = false;
		for (Setting setting : Settings.all()) {
			if (!setting.isClient()) {
				changed |= Settings.ACTIVE.set(setting, copy.get(setting));
			}
		}
		if (changed) {
			dirty = true;
			pushRules(server);
			WorldSystems.settingsChanged();
			SeasonServer.requestSync();
		}
	}

	public static void reset(MinecraftServer server, List<Setting> settings) {
		edit(server, values -> settings.forEach(s -> values.set(s, s.defaultValue)));
	}

	public static void tick(MinecraftServer server) {
		if (dirty) {
			dirty = false;
			save(server);
			for (ServerPlayer player : PlayerLookup.all(server)) {
				sendTo(player);
			}
		}
	}

	public static void save(MinecraftServer server) {
		SettingsFile.save(file(server), Settings.ACTIVE, unknown, s -> !s.isClient());
	}

	public static void sendTo(ServerPlayer player) {
		if (player.connection != null && ServerPlayNetworking.canSend(player, SettingsPayload.TYPE)) {
			ServerPlayNetworking.send(player, SettingsPayload.of(Settings.ACTIVE, mayEdit(player)));
		}
	}

	public static boolean mayEdit(ServerPlayer player) {
		return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
				|| player.level().getServer().isSingleplayerOwner(player.nameAndId());
	}

	/** A change request from a client. The server decides; a modified client cannot get around this check. */
	public static void receive(ServerPlayer player, SettingsPayload payload) {
		if (!mayEdit(player)) {
			LivingSeasons.LOGGER.warn("{} tried to change Living Seasons settings without permission", player.getGameProfile().name());
			sendTo(player);
			return;
		}
		edit(player.level().getServer(), payload::applyTo);
	}
}