package dev.livingseasons.client.screen;

import java.util.Locale;
import java.util.function.DoubleConsumer;

import org.jspecify.annotations.Nullable;

import dev.livingseasons.season.Stage;
import dev.livingseasons.settings.Setting;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** How the value of a setting is written and dragged. */
final class SettingWidgets {
	private SettingWidgets() {
	}

	/** The value as the player reads it, with its unit. */
	static Component text(Setting setting, double value) {
		return switch (setting.type) {
			case SWITCH -> Component.translatable(value != 0 ? "living_seasons.on" : "living_seasons.off");
			case CHOICE -> Component.translatable(setting.optionKey((int) value));
			default -> {
				if (setting.unit.equals("layers_unlimited") && value == 0) {
					yield Component.translatable("living_seasons.unit.unlimited");
				}
				yield Component.translatable("living_seasons.unit." + setting.unit, setting.format(value));
			}
		};
	}

	/** Stages are shown with their name, because nobody knows by heart what stage 7.5 is. */
	static Component hint(Setting setting, double value) {
		if (!setting.unit.equals("stage")) {
			return CommonComponents.EMPTY;
		}
		return Component.translatable("living_seasons.stage." + Stage.ALL[Math.clamp((int) value, 0, 11)].key());
	}

	/** A slider for a number. Settings with a huge range get a finer scale at the lower end. */
	static final class NumberSlider extends AbstractSliderButton {
		private static final int KEY_STEPS = 100;
		private final Setting setting;
		private final DoubleConsumer changed;
		private final double power;

		NumberSlider(Setting setting, int width, double value, DoubleConsumer changed) {
			super(0, 0, width, 20, CommonComponents.EMPTY, 0);
			this.setting = setting;
			this.changed = changed;
			double share = (setting.defaultValue - setting.min) / (setting.max - setting.min);
			this.power = share > 0 && share < 0.12 ? Math.min(4, Math.log(share) / Math.log(0.4)) : 1;
			show(value);
		}

		void show(double value) {
			this.value = Math.pow((value - setting.min) / (setting.max - setting.min), 1 / power);
			setMessage(text(setting, value));
		}

		private double current() {
			double exact = setting.min + (setting.max - setting.min) * Math.pow(value, power);
			if (setting.type == Setting.Type.WHOLE) {
				return Math.rint(exact);
			}
			// As many decimals as one step of the slider can tell apart.
			double unit = setting.max - setting.min > 50 ? 0.5 : setting.max - setting.min > 5 ? 0.1 : 0.05;
			return setting.sanitise(Math.rint(exact / unit) * unit);
		}

		@Override
		public boolean keyPressed(KeyEvent event) {
			if (canChangeValue && (event.isLeft() || event.isRight())) {
				double before = current();
				double step = event.isLeft() ? -1.0 / KEY_STEPS : 1.0 / KEY_STEPS;
				double at = value;
				// Goes on until the number itself moves, so every key press does something.
				do {
					at += step;
					value = Math.clamp(at, 0.0, 1.0);
				} while (current() == before && at > 0 && at < 1);
				applyValue();
				updateMessage();
				return true;
			}
			return super.keyPressed(event);
		}

		@Override
		protected void updateMessage() {
			setMessage(text(setting, current()));
		}

		@Override
		protected void applyValue() {
			changed.accept(current());
		}

		@Override
		protected MutableComponent createNarrationMessage() {
			return Component.translatable("gui.narrate.slider", CommonComponents.optionNameValue(Component.translatable(setting.nameKey()), getMessage()));
		}
	}

	/** True if every word of the search appears in the name, the description, the category or the id. */
	static boolean matches(Setting setting, String search) {
		String all = (Component.translatable(setting.nameKey()).getString() + ' ' + Component.translatable(setting.descriptionKey()).getString() + ' '
				+ Component.translatable(setting.category.nameKey()).getString() + ' ' + setting.id).toLowerCase(Locale.ROOT);
		for (String word : search.toLowerCase(Locale.ROOT).trim().split("\\s+")) {
			if (!all.contains(word)) {
				return false;
			}
		}
		return true;
	}

	/** The nearest switch above this setting that is off, or null. */
	static @Nullable Setting blocker(Setting setting, dev.livingseasons.settings.SettingValues values) {
		for (Setting up = setting.parent(); up != null; up = up.parent()) {
			if (values.get(up) == 0) {
				return up;
			}
		}
		return null;
	}
}