package dev.livingseasons.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** SETTINGS.md comes from the registry. Run "gradlew test -PupdateDocs" after changing a setting. */
class SettingsReferenceTest {
	private static final Path FILE = Path.of(System.getProperty("living_seasons.project", "."), "SETTINGS.md");
	private static final Path TEXTS = Path.of(System.getProperty("living_seasons.project", "."), "src/main/resources/assets/living_seasons/lang/en_us.json");

	private static String text(JsonObject texts, String key) {
		return texts.get(key).getAsString();
	}

	private static String value(JsonObject texts, Setting setting, double value) {
		return switch (setting.type) {
			case SWITCH -> value != 0 ? "On" : "Off";
			case CHOICE -> text(texts, setting.optionKey((int) value));
			default -> {
				if (setting.unit.equals("layers_unlimited") && value == 0) {
					yield text(texts, "living_seasons.unit.unlimited");
				}
				yield text(texts, "living_seasons.unit." + setting.unit).replace("%s", setting.format(value)).replace("%1$s", setting.format(value)).replace("%%", "%");
			}
		};
	}

	private static String reference() throws Exception {
		JsonObject texts = JsonParser.parseString(Files.readString(TEXTS)).getAsJsonObject();
		StringBuilder out = new StringBuilder("# Settings\n\nEvery value of Living Seasons, generated from the mod's own registry. Change them on the settings screen, with\n"
				+ "`/seasons config set <id> <value>`, or in the files. Settings marked *player* belong to you and not to the world.\n");
		for (Category category : Category.ALL) {
			out.append("\n## ").append(text(texts, category.nameKey())).append("\n\n| Setting | What it does | Default | Allowed | ID |\n|---|---|---|---|---|\n");
			for (Setting setting : Settings.in(category)) {
				String allowed = switch (setting.type) {
					case SWITCH -> "On, Off";
					case CHOICE -> String.join(", ", java.util.stream.IntStream.range(0, setting.options.size()).mapToObj(i -> text(texts, setting.optionKey(i))).toList());
					default -> value(texts, setting, setting.min) + " to " + value(texts, setting, setting.max);
				};
				String notes = (setting.isClient() ? " *(player)*" : "") + (setting.isNextWorldOnly() ? " *(new worlds)*" : "");
				out.append("| ").append(text(texts, setting.nameKey())).append(notes).append(" | ").append(text(texts, setting.descriptionKey())).append(" | ")
						.append(value(texts, setting, setting.defaultValue)).append(" | ").append(allowed).append(" | `").append(setting.id).append("` |\n");
			}
		}
		return out.toString();
	}

	@Test
	void referenceIsUpToDate() throws Exception {
		String expected = reference();
		if (Boolean.getBoolean("living_seasons.updateDocs")) {
			Files.writeString(FILE, expected);
		}
		assertEquals(expected, Files.readString(FILE).replace("\r\n", "\n"), "Run gradlew test -PupdateDocs");
	}
}