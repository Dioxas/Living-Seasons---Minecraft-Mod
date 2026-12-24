package dev.livingseasons.client.screen;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.livingseasons.LivingSeasons;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.SettingValues;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/** The settings of one category, or everything that was found. */
final class SettingList extends ContainerObjectSelectionList<SettingList.Row> {
	private static final Identifier RESET_ICON = LivingSeasons.id("icon/reset");
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GREY = 0xFFA0A0A0;
	private static final int DIM = 0xFF707070;
	private static final int CHANGED = 0xFFFFD75E;
	private static final int WARNING = 0xFFFF9A4A;
	private static final int INVALID = 0xFFFF6060;
	private static final int LINE = 10;
	private static final int CONTROL = 118;
	private static final int BOX = 44;
	private static final int RESET = 20;
	private static final int GAP = 4;
	/** Below this width the controls move under the text. */
	private static final int NARROW = 270;

	private final SettingsTarget target;
	private final Runnable changed;

	SettingList(Minecraft client, int width, int height, int x, int y, SettingsTarget target, Runnable changed) {
		super(client, width, height, y, 40);
		this.target = target;
		this.changed = changed;
		setX(x);
	}

	@Override
	public int getRowWidth() {
		return width - 20;
	}

	@Override
	protected int scrollBarX() {
		return getRight() - 7;
	}

	void show(List<Setting> settings, boolean headers, Component whenEmpty) {
		clearEntries();
		Setting previous = null;
		for (Setting setting : settings) {
			if (headers && (previous == null || previous.category != setting.category)) {
				Component name = Component.translatable(setting.category.nameKey());
				addEntry(new Header(name), 18);
			}
			previous = setting;
			SettingRow row = new SettingRow(setting);
			addEntry(row, row.wantedHeight());
		}
		if (settings.isEmpty()) {
			addEntry(new Header(whenEmpty), 18);
		}
		refresh();
		setScrollAmount(0);
	}

	/** Values changed somewhere else, or a switch was flipped that other settings depend on. */
	void refresh() {
		for (Row row : children()) {
			row.refresh();
		}
	}

	abstract static class Row extends ContainerObjectSelectionList.Entry<Row> {
		void refresh() {
		}
	}

	private final class Header extends Row {
		private final Component text;

		Header(Component text) {
			this.text = text;
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
			graphics.centeredText(minecraft.font, text, getContentXMiddle(), getContentYMiddle() - 4, CHANGED);
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return List.of();
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return List.of();
		}
	}

	private final class SettingRow extends Row {
		private final Setting setting;
		private final Component name;
		private final List<FormattedCharSequence> nameLines;
		private final List<FormattedCharSequence> description;
		private final List<AbstractWidget> widgets = new ArrayList<>();
		private final Button reset;
		private final boolean narrow = getRowWidth() < NARROW;
		private SettingWidgets.@Nullable NumberSlider slider;
		private @Nullable EditBox box;
		private @Nullable CycleButton<Integer> cycle;
		/** Set while the row itself writes into its controls, so that they do not report a change. */
		private boolean writing;

		SettingRow(Setting setting) {
			this.setting = setting;
			this.name = Component.translatable(setting.nameKey());
			Font font = minecraft.font;
			int textWidth = narrow ? getRowWidth() - 8 : getRowWidth() - 8 - CONTROL - RESET - 3 * GAP;
			this.nameLines = font.split(name, textWidth);
			this.description = font.split(Component.translatable(setting.descriptionKey()), textWidth);
			switch (setting.type) {
				case SWITCH, CHOICE -> {
					List<Integer> options = new ArrayList<>();
					for (int i = (int) setting.max; i >= 0; i--) {
						options.add(setting.type == Setting.Type.SWITCH ? i : (int) setting.max - i);
					}
					cycle = CycleButton.<Integer>builder(option -> SettingWidgets.text(setting, option), (int) values().get(setting)).withValues(options)
							.displayOnlyValue().create(0, 0, CONTROL, 20, name, (button, option) -> edit(option));
					widgets.add(cycle);
				}
				default -> {
					slider = new SettingWidgets.NumberSlider(setting, CONTROL - BOX - GAP, values().get(setting), this::edit);
					box = new EditBox(font, BOX, 18, name);
					box.setMaxLength(12);
					box.setResponder(this::typed);
					widgets.add(slider);
					widgets.add(box);
				}
			}
			reset = SpriteIconButton.builder(Component.translatable("living_seasons.settings.reset.narration", name), button -> edit(setting.defaultValue), true)
					.width(RESET).sprite(RESET_ICON, 12, 12).build();
			reset.setTooltip(Tooltip.create(Component.translatable("living_seasons.settings.reset.tooltip", SettingWidgets.text(setting, setting.defaultValue))));
			widgets.add(reset);
		}

		private SettingValues values() {
			return target.values;
		}

		int wantedHeight() {
			int text = (nameLines.size() + description.size() + (needsNote() ? 2 : 1)) * LINE + 8;
			return narrow ? text + 24 : Math.max(text, 30);
		}

		/** Keeps a line free for a note that comes and goes, so rows never change their height. */
		private boolean needsNote() {
			return setting.isHeavy(setting.max) || setting.isNextWorldOnly() || setting.parent() != null || setting.unit.equals("stage");
		}

		private void typed(String text) {
			if (writing) {
				return;
			}
			double value = setting.parse(text);
			box.setTextColor(Double.isNaN(value) ? INVALID : WHITE);
			if (!Double.isNaN(value)) {
				change(setting.sanitise(value));
				slider.show(values().get(setting));
				reset.active = values().isChanged(setting);
				changed.run();
			}
		}

		private void edit(double value) {
			if (writing) {
				return;
			}
			change(value);
			SettingList.this.refresh();
			changed.run();
		}

		private void change(double value) {
			values().set(setting, value);
		}

		@Override
		void refresh() {
			writing = true;
			double value = values().get(setting);
			boolean usable = target.mayEdit(setting) && setting.isReachable(values());
			if (cycle != null) {
				cycle.setValue((int) value);
				cycle.active = usable;
				cycle.setTooltip(note(value));
			}
			if (slider != null && box != null) {
				slider.show(value);
				slider.active = usable;
				Component range = Component.translatable("living_seasons.settings.range", SettingWidgets.text(setting, setting.min),
						SettingWidgets.text(setting, setting.max));
				slider.setTooltip(Tooltip.create(range));
				box.setTooltip(Tooltip.create(range));
				if (!box.isFocused() || setting.parse(box.getValue()) != value) {
					box.setValue(setting.format(value));
					box.setTextColor(WHITE);
					box.moveCursorToStart(false);
				}
				box.setEditable(usable);
				box.active = usable;
			}
			reset.active = target.mayEdit(setting) && values().isChanged(setting);
			writing = false;
		}

		private @Nullable Tooltip note(double value) {
			MutableComponent text = noteText(value);
			return text == null ? null : Tooltip.create(text);
		}

		private @Nullable MutableComponent noteText(double value) {
			Setting blocker = SettingWidgets.blocker(setting, values());
			if (blocker != null) {
				return Component.translatable("living_seasons.settings.needs", Component.translatable(blocker.nameKey()));
			}
			if (setting.isHeavy(value)) {
				return Component.translatable("living_seasons.settings.heavy");
			}
			if (setting.isNextWorldOnly() && target.live) {
				return Component.translatable("living_seasons.settings.next_world");
			}
			Component hint = SettingWidgets.hint(setting, value);
			return hint == CommonComponents.EMPTY ? null : hint.copy();
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
			Font font = minecraft.font;
			double value = values().get(setting);
			boolean isChanged = values().isChanged(setting);
			boolean usable = setting.isReachable(values());
			int x = getContentX() + 2;
			int y = getContentY() + 2;
			if (isChanged) {
				graphics.fill(getX(), getY() + 1, getX() + 2, getY() + getHeight() - 1, CHANGED);
			}
			for (FormattedCharSequence line : nameLines) {
				graphics.text(font, line, x, y, !usable ? DIM : isChanged ? CHANGED : WHITE);
				y += LINE;
			}
			for (FormattedCharSequence line : description) {
				graphics.text(font, line, x, y, usable ? GREY : DIM);
				y += LINE;
			}
			Component standard = Component.translatable("living_seasons.settings.default", SettingWidgets.text(setting, setting.defaultValue));
			graphics.text(font, standard, x, y, DIM);
			MutableComponent note = needsNote() ? noteText(value) : null;
			if (note != null) {
				graphics.text(font, note, x, y + LINE, usable && setting.isHeavy(value) ? WARNING : DIM);
			}
			int controlsY = narrow ? getContentBottom() - 21 : getY() + (getHeight() - 20) / 2;
			int right = getContentRight() - 2;
			reset.setPosition(right - RESET, controlsY);
			int left = right - RESET - GAP - CONTROL;
			if (cycle != null) {
				cycle.setPosition(left, controlsY);
			}
			if (slider != null && box != null) {
				slider.setPosition(left, controlsY);
				box.setPosition(left + CONTROL - BOX, controlsY + 1);
			}
			for (AbstractWidget widget : widgets) {
				widget.extractRenderState(graphics);
			}
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return widgets;
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return widgets;
		}
	}
}