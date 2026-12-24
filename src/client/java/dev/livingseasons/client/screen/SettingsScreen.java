package dev.livingseasons.client.screen;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.livingseasons.client.ClientSettings;
import dev.livingseasons.settings.Category;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.Settings;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Every setting of the mod: categories on the left, their settings on the right. Built entirely from the registry. */
public final class SettingsScreen extends Screen {
	private static final int HEADER = 32;
	private static final int FOOTER = 28;
	private static final int GAP = 4;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int NOTICE = 0xFFFFD75E;
	/** Ticks between two transfers while a slider is being dragged. */
	private static final int SEND_INTERVAL = 4;
	/** Time for the server to answer before its values replace what the screen shows. */
	private static final int ANSWER_TIME = 30;

	private final @Nullable Screen parent;
	private final SettingsTarget target;
	private Category category = Category.CALENDAR;
	private String search = "";
	private boolean changedOnly;
	private boolean dirty;
	private int sinceSent = ANSWER_TIME;
	private SettingList settings;
	private CategoryList categories;
	private EditBox searchBox;
	private Button resetCategory;

	public SettingsScreen(@Nullable Screen parent, SettingsTarget target) {
		super(target.title);
		this.parent = parent;
		this.target = target;
	}

	private boolean readOnly() {
		return target.live && !ClientSettings.mayEditWorld();
	}

	@Override
	protected void init() {
		int left = Math.clamp(width / 4, 84, 150);
		int top = HEADER + (readOnly() ? 12 : 0);
		int listHeight = height - top - FOOTER;
		int searchWidth = Math.clamp(width / 3, 90, 180);
		searchBox = new EditBox(font, width - searchWidth - 6, 7, searchWidth, 18, searchBox, Component.translatable("living_seasons.settings.search"));
		searchBox.setHint(Component.translatable("living_seasons.settings.search").withStyle(EditBox.SEARCH_HINT_STYLE));
		searchBox.setValue(search);
		searchBox.setResponder(text -> {
			search = text;
			fill();
		});
		addRenderableWidget(searchBox);
		categories = addRenderableWidget(new CategoryList(minecraft, left, listHeight, 0, top, target, this::open));
		settings = addRenderableWidget(new SettingList(minecraft, width - left, listHeight, left, top, target, () -> dirty = true));

		int buttonWidth = Math.min(110, (width - 6 * GAP) / 5);
		int x = (width - 5 * buttonWidth - 4 * GAP) / 2;
		int y = height - 24;
		add(CycleButton.onOffBuilder(changedOnly).create(x, y, buttonWidth, 20, Component.translatable("living_seasons.settings.changed_only"),
				(button, on) -> {
					changedOnly = on;
					fill();
				}));
		resetCategory = add(Button.builder(Component.translatable("living_seasons.settings.reset_category"), button -> reset(Settings.in(category)))
				.bounds(x + (buttonWidth + GAP), y, buttonWidth, 20).build());
		add(Button.builder(Component.translatable("living_seasons.settings.reset_all"), button -> minecraft.gui.setScreen(new ConfirmScreen(yes -> {
			if (yes) {
				reset(Settings.all());
			}
			minecraft.gui.setScreen(this);
		}, Component.translatable("living_seasons.settings.reset_all.title"), Component.translatable("living_seasons.settings.reset_all.message"))))
				.bounds(x + 2 * (buttonWidth + GAP), y, buttonWidth, 20).build());
		add(Button.builder(Component.translatable("living_seasons.presets.button"), button -> minecraft.gui.setScreen(new PresetsScreen(this, target,
				() -> dirty = true))).bounds(x + 3 * (buttonWidth + GAP), y, buttonWidth, 20).build());
		add(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds(x + 4 * (buttonWidth + GAP), y, buttonWidth, 20).build());
		fill();
		categories.reveal(category);
	}

	private <T extends AbstractWidget> T add(T widget) {
		return addRenderableWidget(widget);
	}

	private void open(Category chosen) {
		category = chosen;
		search = "";
		changedOnly = false;
		rebuildWidgets();
	}

	private void reset(List<Setting> chosen) {
		for (Setting setting : chosen) {
			if (target.mayEdit(setting)) {
				target.values.set(setting, setting.defaultValue);
			}
		}
		dirty = true;
		settings.refresh();
	}

	/** Shows the open category, or everything that fits the search and the filter. */
	private void fill() {
		boolean searching = !search.isBlank();
		boolean everything = searching || changedOnly;
		List<Setting> shown = (everything ? Settings.all() : Settings.in(category)).stream()
				.filter(s -> !searching || SettingWidgets.matches(s, search)).filter(s -> !changedOnly || target.values.isChanged(s)).toList();
		settings.show(shown, everything, Component.translatable(searching ? "living_seasons.settings.none" : "living_seasons.settings.none_changed"));
		categories.mark(everything ? null : category);
		resetCategory.active = !everything;
	}

	@Override
	public void tick() {
		sinceSent++;
		if (dirty && sinceSent >= SEND_INTERVAL) {
			send();
		} else if (target.live && !dirty && sinceSent == ANSWER_TIME || target.live && sinceSent > ANSWER_TIME && !target.values.equals(Settings.ACTIVE)) {
			// Somebody else changed something, or the server corrected or refused a value.
			for (Setting setting : Settings.all()) {
				target.values.set(setting, Settings.ACTIVE.get(setting));
			}
			settings.refresh();
		}
	}

	private void send() {
		dirty = false;
		sinceSent = 0;
		target.apply();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		int space = searchBox.getX() - 12;
		String text = font.plainSubstrByWidth(title.getString(), space);
		graphics.text(font, text, 8, 12, WHITE);
		if (readOnly()) {
			graphics.text(font, font.plainSubstrByWidth(Component.translatable("living_seasons.settings.read_only").getString(), width - 16), 8, HEADER - 2, NOTICE);
		}
	}

	@Override
	public void removed() {
		if (dirty) {
			send();
		}
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}
}