package dev.livingseasons.settings;

import java.util.List;
import java.util.Locale;

/**
 * One configurable value. Everything is stored as a double (switches are 0 or 1, choices are an index), so reading a
 * setting in a hot loop is a single array access.
 */
public final class Setting {
	public enum Type { SWITCH, WHOLE, DECIMAL, CHOICE }

	public final int index;
	public final String id;
	public final Category category;
	public final Type type;
	public final double defaultValue;
	public final double min;
	public final double max;
	public final String unit;
	public final List<String> options;
	private Setting parent;
	private double heavyAbove = Double.POSITIVE_INFINITY;
	private boolean nextWorldOnly;
	private boolean perPlayer;

	Setting(int index, String id, Category category, Type type, double defaultValue, double min, double max, String unit,
			List<String> options) {
		if (defaultValue < min || defaultValue > max) {
			throw new IllegalArgumentException("Default of " + id + " is outside its range");
		}
		this.index = index;
		this.id = id;
		this.category = category;
		this.type = type;
		this.defaultValue = defaultValue;
		this.min = min;
		this.max = max;
		this.unit = unit;
		this.options = options;
	}

	/** The switch that has to be on for this setting to matter. */
	Setting under(Setting parent) {
		this.parent = parent;
		return this;
	}

	/** Values above this show a performance warning. */
	Setting heavyAbove(double value) {
		this.heavyAbove = value;
		return this;
	}

	Setting nextWorldOnly() {
		this.nextWorldOnly = true;
		return this;
	}

	/** Belongs to the player's own installation although it is listed outside the client category. */
	Setting perPlayer() {
		this.perPlayer = true;
		return this;
	}

	public Setting parent() {
		return parent;
	}

	public boolean isNextWorldOnly() {
		return nextWorldOnly;
	}

	public boolean isHeavy(double value) {
		return value > heavyAbove;
	}

	public boolean isClient() {
		return perPlayer || category == Category.CLIENT;
	}

	public boolean on() {
		return Settings.ACTIVE.values[index] != 0;
	}

	public double get() {
		return Settings.ACTIVE.values[index];
	}

	public int whole() {
		return (int) Settings.ACTIVE.values[index];
	}

	/** True if every switch above this one is on in the given set. */
	public boolean isReachable(SettingValues values) {
		for (Setting up = parent; up != null; up = up.parent) {
			if (values.get(up) == 0) {
				return false;
			}
		}
		return true;
	}

	/** Forces any number into the allowed range and type. */
	public double sanitise(double value) {
		if (Double.isNaN(value)) {
			return defaultValue;
		}
		double inside = Math.clamp(value, min, max);
		return type == Type.DECIMAL ? Math.round(inside * 1000.0) / 1000.0 : Math.rint(inside);
	}

	/** Reads what a player or a file wrote. Returns NaN if it does not fit this setting at all. */
	public double parse(String text) {
		String clean = text.trim().toLowerCase(Locale.ROOT);
		switch (type) {
			case SWITCH -> {
				return switch (clean) {
					case "true", "on", "1" -> 1;
					case "false", "off", "0" -> 0;
					default -> Double.NaN;
				};
			}
			case CHOICE -> {
				int option = options.indexOf(clean);
				return option < 0 ? Double.NaN : option;
			}
			default -> {
				try {
					double value = Double.parseDouble(clean.replace(',', '.'));
					return Double.isFinite(value) ? value : Double.NaN;
				} catch (NumberFormatException e) {
					return Double.NaN;
				}
			}
		}
	}

	public String format(double value) {
		return switch (type) {
			case SWITCH -> value != 0 ? "true" : "false";
			case CHOICE -> options.get((int) value);
			case WHOLE -> Long.toString(Math.round(value));
			case DECIMAL -> value == Math.rint(value) ? Long.toString(Math.round(value)) : Double.toString(value);
		};
	}

	public String nameKey() {
		return "living_seasons.setting." + id;
	}

	public String descriptionKey() {
		return nameKey() + ".desc";
	}

	public String optionKey(int option) {
		return "living_seasons.option." + options.get(option);
	}

	@Override
	public String toString() {
		return id;
	}
}