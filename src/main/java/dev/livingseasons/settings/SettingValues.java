package dev.livingseasons.settings;

import java.util.Arrays;

/** A complete set of values, one per registered setting. */
public final class SettingValues {
	final double[] values;

	public SettingValues() {
		values = new double[Settings.all().size()];
		for (Setting setting : Settings.all()) {
			values[setting.index] = setting.defaultValue;
		}
	}

	private SettingValues(double[] values) {
		this.values = values;
	}

	public double get(Setting setting) {
		return values[setting.index];
	}

	/** Returns true if the stored value changed. */
	public boolean set(Setting setting, double value) {
		double clean = setting.sanitise(value);
		if (values[setting.index] == clean) {
			return false;
		}
		values[setting.index] = clean;
		return true;
	}

	public boolean isChanged(Setting setting) {
		return values[setting.index] != setting.defaultValue;
	}

	public SettingValues copy() {
		return new SettingValues(values.clone());
	}

	public double[] toArray() {
		return values.clone();
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof SettingValues that && Arrays.equals(values, that.values);
	}

	@Override
	public int hashCode() {
		return Arrays.hashCode(values);
	}
}