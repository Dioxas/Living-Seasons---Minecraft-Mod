package dev.livingseasons.client.screen;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.Blaze3D;

import dev.livingseasons.settings.Preset;
import dev.livingseasons.settings.SettingValues;
import dev.livingseasons.settings.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Loads the included presets and manages the player's own ones. */
final class PresetsScreen extends Screen {
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GREY = 0xFFA0A0A0;
	private static final int NOTICE = 0xFFFFD75E;
	private static final int TOP = 24;
	private static final int BOTTOM = 66;
	private static final int GAP = 4;

	private final Screen parent;
	private final SettingsTarget target;
	private final Runnable changed;
	private Component message = Component.translatable("living_seasons.presets.hint");
	private boolean notice;
	private EditBox name;
	private PresetList list;

	PresetsScreen(Screen parent, SettingsTarget target, Runnable changed) {
		super(Component.translatable("living_seasons.presets.title"));
		this.parent = parent;
		this.target = target;
		this.changed = changed;
	}

	/** Loading a preset only makes sense where the player may change the world. */
	private boolean mayLoad() {
		return target.mayEdit(Settings.SEASON_LENGTH);
	}

	@Override
	protected void init() {
		list = addRenderableWidget(new PresetList(minecraft, width, height - TOP - BOTTOM));
		int full = Math.min(width - 16, 340);
		int left = (width - full) / 2;
		int third = (full - 2 * GAP) / 3;
		int y = height - 48;
		name = new EditBox(font, left, y + 1, full - third - GAP, 18, name, Component.translatable("living_seasons.presets.name"));
		name.setHint(Component.translatable("living_seasons.presets.name").withStyle(EditBox.SEARCH_HINT_STYLE));
		name.setMaxLength(48);
		addRenderableWidget(name);
		addRenderableWidget(Button.builder(Component.translatable("living_seasons.presets.save"), button -> save(Presets.text(target.values)))
				.bounds(left + full - third, y, third, 20).build());
		y += 23;
		addRenderableWidget(Button.builder(Component.translatable("living_seasons.presets.import"), button -> paste()).bounds(left, y, third, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("living_seasons.presets.folder"), button -> Blaze3D.openPath(Presets.folder()))
				.bounds(left + third + GAP, y, third, 20).build());
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds(left + full - third, y, third, 20).build());
	}

	private void say(String key, Object... values) {
		message = Component.translatable("living_seasons.presets." + key, values);
		notice = true;
		minecraft.getNarrator().saySystemNow(message);
	}

	private void save(String text) {
		String clean = Presets.clean(name.getValue());
		if (clean.isEmpty()) {
			clean = free(Component.translatable("living_seasons.preset.living_seasons").getString());
		} else if (Presets.exists(clean)) {
			say("name_taken");
			return;
		}
		if (Presets.save(clean, text)) {
			say("saved", clean);
			name.setValue("");
			list.fill();
		} else {
			say("failed");
		}
	}

	/** The name itself, or with the first number that is not taken yet. */
	private static String free(String base) {
		String clean = Presets.clean(base);
		for (int i = 1;; i++) {
			String candidate = clean + " " + i;
			if (!Presets.exists(candidate)) {
				return candidate;
			}
		}
	}

	private void paste() {
		SettingValues values = Presets.parse(minecraft.keyboardHandler.getClipboard());
		if (values == null) {
			say("import_failed");
		} else {
			save(Presets.text(values));
		}
	}

	private void loaded(Component preset) {
		changed.run();
		say("loaded", preset);
	}

	@Override
	public void onFilesDrop(List<java.nio.file.Path> files) {
		for (java.nio.file.Path file : files) {
			try {
				SettingValues values = Presets.parse(java.nio.file.Files.readString(file));
				if (values == null) {
					say("import_failed");
				} else {
					String own = file.getFileName().toString().replaceAll("(?i)\\.json$", "");
					name.setValue(Presets.exists(Presets.clean(own)) ? free(own) : own);
					save(Presets.text(values));
				}
			} catch (java.io.IOException e) {
				say("import_failed");
			}
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		graphics.centeredText(font, title, width / 2, 8, WHITE);
		graphics.centeredText(font, font.plainSubstrByWidth(message.getString(), width - 8), width / 2, height - 61, notice ? NOTICE : GREY);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	private final class PresetList extends ContainerObjectSelectionList<Row> {
		PresetList(Minecraft client, int width, int height) {
			super(client, width, height, TOP, 26);
			fill();
		}

		void fill() {
			clearEntries();
			addEntry(new Row(Component.translatable("living_seasons.presets.built_in"), null, List.of()));
			for (Preset preset : Preset.values()) {
				Component title = Component.translatable(preset.nameKey());
				Button load = button("load", 60, () -> {
					preset.apply(target.values);
					loaded(title);
				});
				load.active = mayLoad();
				addEntry(new Row(title, Component.translatable(preset.nameKey() + ".desc"), List.of(load)));
			}
			List<String> own = Presets.names();
			if (!own.isEmpty()) {
				addEntry(new Row(Component.translatable("living_seasons.presets.own"), null, List.of()));
			}
			for (String preset : own) {
				addEntry(ownRow(preset));
			}
		}

		private Row ownRow(String preset) {
			Button load = button("load", 50, () -> {
				SettingValues values = Presets.parse(Presets.read(preset));
				if (values == null) {
					say("import_failed");
				} else {
					Presets.load(values, target);
					loaded(Component.literal(preset));
				}
			});
			load.active = mayLoad();
			Button export = icon("⎘", "export", () -> {
				String text = Presets.read(preset);
				if (text != null) {
					minecraft.keyboardHandler.setClipboard(text);
					say("exported");
				}
			});
			Button rename = icon("✎", "rename", () -> {
				String wanted = Presets.clean(name.getValue());
				if (wanted.isEmpty()) {
					name.setValue(preset);
					PresetsScreen.this.setFocused(name);
					say("name");
				} else if (Presets.exists(wanted) && !wanted.equalsIgnoreCase(preset)) {
					say("name_taken");
				} else if (Presets.rename(preset, wanted)) {
					say("saved", wanted);
					name.setValue("");
					fill();
				} else {
					say("failed");
				}
			});
			Button delete = icon("✕", "delete", () -> minecraft.gui.setScreen(new ConfirmScreen(yes -> {
				if (yes) {
					Presets.delete(preset);
				}
				minecraft.gui.setScreen(PresetsScreen.this);
				list.fill();
			}, Component.translatable("living_seasons.presets.delete.title"), Component.literal(preset))));
			return new Row(Component.literal(preset), null, List.of(load, export, rename, delete));
		}

		private Button button(String key, int width, Runnable action) {
			return Button.builder(Component.translatable("living_seasons.presets." + key), b -> action.run()).size(width, 20).build();
		}

		private Button icon(String symbol, String key, Runnable action) {
			Component text = Component.translatable("living_seasons.presets." + key);
			return Button.builder(Component.literal(symbol), b -> action.run()).size(20, 20).tooltip(Tooltip.create(text))
					.createNarration(narration -> text.copy()).build();
		}

		@Override
		public int getRowWidth() {
			return Math.min(width - 24, 340);
		}
	}

	private final class Row extends ContainerObjectSelectionList.Entry<Row> {
		private final Component title;
		private final Component description;
		private final List<Button> buttons;

		Row(Component title, Component description, List<Button> buttons) {
			this.title = title;
			this.description = description;
			this.buttons = new ArrayList<>(buttons);
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
			if (buttons.isEmpty()) {
				graphics.text(font, title, getContentX(), getContentBottom() - 9, NOTICE);
				return;
			}
			int x = getContentRight();
			for (int i = buttons.size() - 1; i >= 0; i--) {
				Button button = buttons.get(i);
				x -= button.getWidth();
				button.setPosition(x, getContentY() + 1);
				button.extractRenderState(graphics);
				x -= 2;
			}
			int space = x - getContentX() - 2;
			graphics.text(font, font.plainSubstrByWidth(title.getString(), space), getContentX(), getContentY() + (description == null ? 7 : 2), WHITE);
			if (description != null) {
				graphics.text(font, font.plainSubstrByWidth(description.getString(), space), getContentX(), getContentY() + 12, GREY);
			}
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return buttons;
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return buttons;
		}
	}
}