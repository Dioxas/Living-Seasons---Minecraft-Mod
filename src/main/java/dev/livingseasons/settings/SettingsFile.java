package dev.livingseasons.settings;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.livingseasons.LivingSeasons;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Readable JSON files. Missing entries use the default, invalid ones are corrected with a log message and unknown
 * ones are kept, so a file from a newer version survives a downgrade.
 */
public final class SettingsFile {
	public static final int VERSION = 4;
	/** Defaults of version 1 that have changed. A file that still holds one gets the new default. */
	private static final Map<String, Double> OLD_DEFAULTS = Map.of("leaves.turn_until", 7.0, "leaves.fall_until", 8.8, "leaves.trail_interval", 10.0);
	/** The same for version 2. */
	private static final Map<String, Double> OLD_DEFAULTS_2 = Map.of("avalanches.min_loose", 4.0, "fire.grass_chance", 45.0, "performance.chunks_per_second", 30.0);
	/** The same for version 3. */
	private static final Map<String, Double> OLD_DEFAULTS_3 = Map.of("leaves.trail_interval", 2.0, "leaves.trail_layers", 3.0);
	/** Settings of version 1 that no longer exist. */
	private static final String REMOVED = "mud.slowdown";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	/** The parsed file: the clean values and everything this version did not recognise. */
	public record Loaded(SettingValues values, JsonObject unknown) {
	}

	private SettingsFile() {
	}

	public static Loaded read(Path path) {
		if (!Files.isRegularFile(path)) {
			return new Loaded(new SettingValues(), new JsonObject());
		}
		try {
			return parse(Files.readString(path, StandardCharsets.UTF_8), path.getFileName().toString());
		} catch (IOException | RuntimeException e) {
			LivingSeasons.LOGGER.error("Could not read {}. Using default settings; the old file is kept as .broken", path, e);
			try {
				Files.copy(path, path.resolveSibling(path.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException copyError) {
				LivingSeasons.LOGGER.warn("Could not keep a copy of the broken file", copyError);
			}
			return new Loaded(new SettingValues(), new JsonObject());
		}
	}

	/** Throws a RuntimeException if the text is not a JSON object. */
	public static Loaded parse(String text, String source) {
		JsonObject root = migrate(JsonParser.parseString(text).getAsJsonObject());
		SettingValues values = new SettingValues();
		JsonObject unknown = new JsonObject();
		JsonElement settings = root.get("settings");
		if (settings != null && settings.isJsonObject()) {
			for (Map.Entry<String, JsonElement> entry : settings.getAsJsonObject().entrySet()) {
				Setting setting = Settings.byId(entry.getKey());
				if (setting == null) {
					unknown.add(entry.getKey(), entry.getValue());
					continue;
				}
				double value = entry.getValue().isJsonPrimitive() ? setting.parse(entry.getValue().getAsString()) : Double.NaN;
				double clean = setting.sanitise(value);
				if (Double.isNaN(value) || Math.abs(clean - value) > 0.0006) {
					LivingSeasons.LOGGER.warn("{}: '{}' is not valid for {}, using {}", source, entry.getValue(), setting.id,
							setting.format(clean));
				}
				values.set(setting, clean);
			}
		}
		return new Loaded(values, unknown);
	}

	/** Converts older files one step at a time. */
	private static JsonObject migrate(JsonObject root) {
		JsonElement version = root.get("version");
		int found = version != null && version.isJsonPrimitive() && version.getAsJsonPrimitive().isNumber() ? version.getAsInt() : 0;
		if (found == 0 && !root.has("settings")) {
			// A hand-written file without the outer object: treat every entry as a setting.
			JsonObject wrapped = new JsonObject();
			wrapped.add("settings", root);
			return wrapped;
		}
		if (found < VERSION && root.get("settings") instanceof JsonObject settings) {
			if (found == 1) {
				settings.remove(REMOVED);
				forget(settings, OLD_DEFAULTS);
			}
			if (found >= 1 && found <= 2) {
				forget(settings, OLD_DEFAULTS_2);
			}
			if (found >= 1) {
				forget(settings, OLD_DEFAULTS_3);
			}
		}
		return root;
	}

	private static void forget(JsonObject settings, Map<String, Double> defaults) {
		defaults.forEach((id, old) -> {
			if (settings.get(id) instanceof JsonPrimitive value && value.isNumber() && value.getAsDouble() == old) {
				settings.remove(id);
			}
		});
	}

	public static String write(SettingValues values, JsonObject unknown, Predicate<Setting> filter) {
		JsonObject settings = new JsonObject();
		for (Setting setting : Settings.all()) {
			if (filter.test(setting)) {
				settings.add(setting.id, toJson(setting, values.get(setting)));
			}
		}
		for (Map.Entry<String, JsonElement> entry : unknown.entrySet()) {
			settings.add(entry.getKey(), entry.getValue());
		}
		JsonObject root = new JsonObject();
		root.addProperty("version", VERSION);
		root.add("settings", settings);
		return GSON.toJson(root);
	}

	private static JsonPrimitive toJson(Setting setting, double value) {
		return switch (setting.type) {
			case SWITCH -> new JsonPrimitive(value != 0);
			case WHOLE -> new JsonPrimitive(Math.round(value));
			case DECIMAL -> new JsonPrimitive(value);
			case CHOICE -> new JsonPrimitive(setting.format(value));
		};
	}

	/** Writes to a temporary file first, so a crash can never leave half a file behind. */
	public static void save(Path path, SettingValues values, JsonObject unknown, Predicate<Setting> filter) {
		try {
			Files.createDirectories(path.getParent());
			Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
			Files.writeString(temporary, write(values, unknown, filter), StandardCharsets.UTF_8);
			Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LivingSeasons.LOGGER.error("Could not save settings to {}", path, e);
		}
	}
}
