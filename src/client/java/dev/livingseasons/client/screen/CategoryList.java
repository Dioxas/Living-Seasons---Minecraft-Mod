package dev.livingseasons.client.screen;

import java.util.List;
import java.util.function.Consumer;

import dev.livingseasons.settings.Category;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;

/** The categories on the left-hand side. */
final class CategoryList extends ContainerObjectSelectionList<CategoryList.Row> {
	private static final int MARK = 0xFFFFD75E;
	private final SettingsTarget target;

	CategoryList(Minecraft client, int width, int height, int x, int y, SettingsTarget target, Consumer<Category> chosen) {
		super(client, width, height, y, 22);
		this.target = target;
		setX(x);
		for (Category category : Category.ALL) {
			addEntry(new Row(category, chosen));
		}
	}

	@Override
	public int getRowWidth() {
		return width - 12;
	}

	@Override
	public int getRowLeft() {
		return getX() + 3;
	}

	@Override
	protected int scrollBarX() {
		return getRight() - 7;
	}

	/** Marks the open category, or none while searching. */
	void mark(Category open) {
		for (Row row : children()) {
			row.button.active = row.category != open;
		}
	}

	void reveal(Category category) {
		for (Row row : children()) {
			if (row.category == category) {
				scrollToEntry(row);
			}
		}
	}

	final class Row extends ContainerObjectSelectionList.Entry<Row> {
		private final Category category;
		private final List<Setting> settings;
		private final Button button;

		Row(Category category, Consumer<Category> chosen) {
			this.category = category;
			this.settings = Settings.in(category);
			this.button = Button.builder(Component.translatable(category.nameKey()), b -> chosen.accept(category)).size(getRowWidth(), 20).build();
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
			button.setPosition(getX(), getY() + 1);
			button.extractRenderState(graphics);
			for (int i = 0; i < settings.size(); i++) {
				if (target.values.isChanged(settings.get(i))) {
					graphics.fill(getX() + 2, getY() + 3, getX() + 4, getY() + 19, MARK);
					return;
				}
			}
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return List.of(button);
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return List.of(button);
		}
	}
}