package dev.livingseasons.client.screen;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.google.gson.JsonObject;

import dev.livingseasons.LivingSeasons;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.SettingValues;
import dev.livingseasons.settings.Settings;
import dev.livingseasons.settings.SettingsFile;
import net.fabricmc.loader.api.FabricLoader;

/** The player's own presets: one readable file each, so they can be shared like any other file. */
final class Presets {
	private static final String ENDING = ".json";
	private static final int LONGEST_NAME = 48;

	private Presets() {
	}

	static Path folder() {
		Path folder = FabricLoader.getInstance().getConfigDir().resolve("living_seasons-presets");
		try {
			Files.createDirectories(folder);
		} catch (IOException e) {
			LivingSeasons.LOGGER.error("Could not create {}", folder, e);
		}
		return folder;
	}

	static List<String> names() {
		try (Stream<Path> files = Files.list(folder())) {
			return files.map(file -> file.getFileName().toString()).filter(name -> name.toLowerCase(Locale.ROOT).endsWith(ENDING))
					.map(name -> name.substring(0, name.length() - ENDING.length())).sorted(String.CASE_INSENSITIVE_ORDER).toList();
		} catch (IOException e) {
			LivingSeasons.LOGGER.error("Could not list the presets", e);
			return List.of();
		}
	}

	/** Turns what the player typed into a name every system accepts for a file. Empty if nothing is left. */
	static String clean(String name) {
		String clean = name.replaceAll("[^\\p{L}\\p{N} _()'-]", "").trim();
		clean = clean.substring(0, Math.min(LONGEST_NAME, clean.length())).trim();
		return clean.matches("(?i)con|prn|aux|nul|(com|lpt)\\d") ? clean + "_" : clean;
	}

	static boolean exists(String name) {
		return names().stream().anyMatch(name::equalsIgnoreCase);
	}

	private static Path file(String name) {
		return folder().resolve(name + ENDING);
	}

	static String text(SettingValues values) {
		return SettingsFile.write(values, new JsonObject(), s -> !s.isClient());
	}

	static boolean save(String name, String text) {
		try {
			Files.writeString(file(name), text, StandardCharsets.UTF_8);
			return true;
		} catch (IOException e) {
			LivingSeasons.LOGGER.error("Could not save the preset {}", name, e);
			return false;
		}
	}

	static @Nullable String read(String name) {
		try {
			return Files.readString(file(name), StandardCharsets.UTF_8);
		} catch (IOException e) {
			LivingSeasons.LOGGER.error("Could not read the preset {}", name, e);
			return null;
		}
	}

	static boolean rename(String from, String to) {
		try {
			Files.move(file(from), file(to));
			return true;
		} catch (IOException e) {
			LivingSeasons.LOGGER.error("Could not rename the preset {}", from, e);
			return false;
		}
	}

	static boolean delete(String name) {
		try {
			return Files.deleteIfExists(file(name));
		} catch (IOException e) {
			LivingSeasons.LOGGER.error("Could not delete the preset {}", name, e);
			return false;
		}
	}

	/** Reads shared text. Null if it is not a preset. */
	static @Nullable SettingValues parse(@Nullable String text) {
		if (text == null || !text.contains("{")) {
			return null;
		}
		try {
			return SettingsFile.parse(text, "preset").values();
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** Takes over the gameplay values and leaves the player's own display settings alone. */
	static void load(SettingValues from, SettingsTarget target) {
		for (Setting setting : Settings.all()) {
			if (!setting.isClient() && target.mayEdit(setting)) {
				target.values.set(setting, from.get(setting));
			}
		}
	}
}