package dev.livingseasons.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsTest {
	private static final JsonObject NOTHING = new JsonObject();

	@Test
	void everySettingSurvivesAFile() {
		SettingValues values = new SettingValues();
		for (Setting setting : Settings.all()) {
			values.set(setting, setting.defaultValue == setting.max ? setting.min : setting.max);
			assertTrue(values.isChanged(setting), setting.id);
		}
		assertEquals(values, SettingsFile.parse(SettingsFile.write(values, NOTHING, s -> true), "test").values());
	}

	@Test
	void badFilesNeverCrash(@TempDir Path folder) throws Exception {
		Path file = folder.resolve("settings.json");
		for (String text : new String[] {"", "{", "[]", "null", "{\"settings\": 5}", "{\"version\": \"x\"}"}) {
			Files.writeString(file, text);
			assertEquals(new SettingValues(), SettingsFile.read(file).values(), text);
		}
	}

	@Test
	void invalidEntriesAreCorrectedAndUnknownOnesKept() {
		SettingsFile.Loaded loaded = SettingsFile.parse(
				"{\"version\":1,\"settings\":{\"snow.speed\":9999,\"avalanches.difference\":\"many\",\"future.thing\":7}}", "test");
		assertEquals(Settings.SNOW_SPEED.max, loaded.values().get(Settings.SNOW_SPEED));
		assertEquals(13, loaded.values().get(Settings.AVALANCHE_DIFFERENCE));
		assertTrue(SettingsFile.write(loaded.values(), loaded.unknown(), s -> true).contains("future.thing"));
	}

	@Test
	void oldFilesWithoutAVersionStillLoad() {
		assertEquals(20, SettingsFile.parse("{\"avalanches.difference\": 20}", "test").values().get(Settings.AVALANCHE_DIFFERENCE));
	}

	@Test
	void valuesReadBackTheWayTheyArePrinted() {
		for (Setting setting : Settings.all()) {
			for (double value : new double[] {setting.min, setting.defaultValue, setting.max}) {
				assertEquals(setting.sanitise(value), setting.parse(setting.format(value)), 1e-9, setting.id);
			}
		}
	}

	@Test
	void presets() {
		for (Preset preset : Preset.values()) {
			SettingValues values = new SettingValues();
			values.set(Settings.THERMOMETER, 0);
			preset.apply(values);
			assertEquals(0, values.get(Settings.THERMOMETER), "presets leave client settings alone");
		}
		SettingValues cozy = new SettingValues();
		Preset.COZY.apply(cozy);
		for (Setting off : new Setting[] {Settings.BODY, Settings.AVALANCHES, Settings.ROOFS, Settings.WILDFIRES}) {
			assertEquals(0, cozy.get(off), off.id);
		}
		SettingValues normal = cozy.copy();
		Preset.LIVING_SEASONS.apply(normal);
		assertEquals(new SettingValues(), normal);
	}

	/** Every setting must be used by code other than the registry and the presets. */
	@Test
	void everySettingIsRead() throws Exception {
		StringBuilder code = new StringBuilder();
		for (String root : new String[] {"src/main/java", "src/client/java"}) {
			try (var files = Files.walk(Path.of(root))) {
				for (Path file : files.filter(f -> f.toString().endsWith(".java") && !f.endsWith("Settings.java") && !f.endsWith("Preset.java")).toList()) {
					code.append(Files.readString(file));
				}
			}
		}
		for (var field : Settings.class.getDeclaredFields()) {
			Class<?> type = field.getType();
			if (type == Setting.class || type == Setting[].class || type == Settings.Effect.class) {
				assertTrue(code.toString().matches("(?s).*Settings\\." + field.getName() + "\\b.*"), field.getName() + " is never read");
			}
		}
	}

	@Test
	void namesAndDescriptionsInBothLanguages() {
		for (String language : new String[] {"en_us", "pt_pt"}) {
			var stream = SettingsTest.class.getResourceAsStream("/assets/living_seasons/lang/" + language + ".json");
			assertNotNull(stream, language);
			JsonObject texts = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
			String missing = Settings.all().stream().flatMap(s -> {
				var keys = java.util.stream.Stream.of(s.nameKey(), s.descriptionKey());
				return s.type == Setting.Type.CHOICE
						? java.util.stream.Stream.concat(keys, java.util.stream.IntStream.range(0, s.options.size()).mapToObj(s::optionKey)) : keys;
			}).filter(key -> !texts.has(key) || texts.get(key).getAsString().isBlank()).distinct().collect(Collectors.joining(", "));
			assertEquals("", missing, language);
			for (Category category : Category.ALL) {
				assertTrue(texts.has("living_seasons.category." + category.key()), category.key());
			}
		}
	}

	@Test
	void parentsAreSwitchesInTheRegistry() {
		for (Setting setting : Settings.all()) {
			if (setting.parent() != null) {
				assertEquals(Setting.Type.SWITCH, setting.parent().type, setting.id);
				assertFalse(setting.parent() == setting);
			}
		}
	}

	@Test
	void oldDefaultsAreReplacedAndOwnValuesKept() {
		String old = "{\"version\": 1, \"settings\": {\"leaves.turn_until\": 7.0, \"leaves.fall_until\": 9.5, \"leaves.trail_interval\": 10, \"mud.slowdown\": 15.0}}";
		SettingsFile.Loaded loaded = SettingsFile.parse(old, "test");
		assertEquals(Settings.LEAF_TURN_UNTIL.defaultValue, loaded.values().get(Settings.LEAF_TURN_UNTIL));
		assertEquals(9.5, loaded.values().get(Settings.LEAF_FALL_UNTIL));
		assertEquals(Settings.PILE_TRAIL_INTERVAL.defaultValue, loaded.values().get(Settings.PILE_TRAIL_INTERVAL));
		assertTrue(loaded.unknown().entrySet().isEmpty());
		loaded = SettingsFile.parse("{\"version\": 2, \"settings\": {\"avalanches.min_loose\": 4, \"fire.grass_chance\": 30, \"leaves.turn_until\": 7.0}}", "test");
		assertEquals(13, loaded.values().get(Settings.AVALANCHE_LOOSE));
		assertEquals(30, loaded.values().get(Settings.GRASS_FIRE_CHANCE));
		assertEquals(7, loaded.values().get(Settings.LEAF_TURN_UNTIL));
		loaded = SettingsFile.parse("{\"version\": 3, \"settings\": {\"leaves.trail_layers\": 3, \"leaves.trail_interval\": 5, \"fire.grass_chance\": 45}}", "test");
		assertEquals(16, loaded.values().get(Settings.PILE_TRAIL_LAYERS));
		assertEquals(5, loaded.values().get(Settings.PILE_TRAIL_INTERVAL));
		assertEquals(45, loaded.values().get(Settings.GRASS_FIRE_CHANCE));
	}
}
