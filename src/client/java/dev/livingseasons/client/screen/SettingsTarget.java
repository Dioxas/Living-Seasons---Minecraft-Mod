package dev.livingseasons.client.screen;

import java.util.function.Consumer;
import java.util.function.Predicate;

import dev.livingseasons.client.ClientSettings;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.SettingValues;
import dev.livingseasons.settings.Settings;
import dev.livingseasons.settings.SettingsFile;
import dev.livingseasons.settings.WorldSettings;
import net.minecraft.network.chat.Component;

/** Which set of values the settings screen works on, and what happens when one of them changes. */
public final class SettingsTarget {
	public final Component title;
	public final SettingValues values;
	/** True for the values of a running world, which other players may change at the same time. */
	public final boolean live;
	private final Predicate<Setting> editable;
	private final Consumer<SettingValues> apply;

	private SettingsTarget(String title, SettingValues values, boolean live, Predicate<Setting> editable, Consumer<SettingValues> apply) {
		this.title = Component.translatable(title);
		this.values = values;
		this.live = live;
		this.editable = editable;
		this.apply = apply;
	}

	public static SettingsTarget world() {
		return new SettingsTarget("living_seasons.settings.title", Settings.ACTIVE.copy(), true, s -> s.isClient() || ClientSettings.mayEditWorld(),
				ClientSettings::apply);
	}

	public static SettingsTarget newWorlds() {
		SettingsFile.Loaded loaded = SettingsFile.read(WorldSettings.newWorldDefaults());
		return new SettingsTarget("living_seasons.settings.title.new_worlds", withOwn(loaded.values()), false, s -> true, values -> {
			SettingsFile.save(WorldSettings.newWorldDefaults(), values, loaded.unknown(), s -> !s.isClient());
			ClientSettings.applyOwn(values);
		});
	}

	/** The world being created right now. */
	public static SettingsTarget creating(SettingValues chosen, Runnable changed) {
		return new SettingsTarget("living_seasons.settings.title.creating", withOwn(chosen), false, s -> true, values -> {
			for (Setting setting : Settings.all()) {
				chosen.set(setting, values.get(setting));
			}
			ClientSettings.applyOwn(values);
			changed.run();
		});
	}

	/** Shows the player's own settings next to gameplay values that come from somewhere else. */
	private static SettingValues withOwn(SettingValues gameplay) {
		SettingValues values = gameplay.copy();
		for (Setting setting : Settings.all()) {
			if (setting.isClient()) {
				values.set(setting, Settings.ACTIVE.get(setting));
			}
		}
		return values;
	}

	public boolean mayEdit(Setting setting) {
		return editable.test(setting);
	}

	public void apply() {
		apply.accept(values);
	}
}