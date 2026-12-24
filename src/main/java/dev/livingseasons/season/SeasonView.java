package dev.livingseasons.season;

import dev.livingseasons.settings.Settings;
import net.minecraft.world.level.Level;

/**
 * What the world looks like right now, as plain numbers. The server fills {@link #SERVER}, network packets fill
 * {@link #CLIENT}. In single player both live in the same process, so they must stay separate objects.
 */
public final class SeasonView {
	public static final SeasonView SERVER = new SeasonView();
	public static final SeasonView CLIENT = new SeasonView();

	public volatile double year;
	public volatile double daylight = 0.5;
	public volatile int stage;
	public volatile int day = 1;
	public volatile int daysPerSeason = 18;
	public volatile long toNextStage;
	public volatile long toNextSeason;
	/** Direction the wind blows towards, in radians, and its current speed including gusts (about 0 to 2). */
	public volatile double windAngle;
	public volatile double windSpeed;
	public volatile boolean blizzard;
	/** Calendar ticks since the world began. Only grows. */
	public volatile long total;
	/** Ticks since the last rain. */
	public volatile long dryTicks;

	public static SeasonView of(Level level) {
		return level.isClientSide() ? CLIENT : SERVER;
	}

	public Stage currentStage() {
		return Stage.ALL[stage];
	}

	public double windX() {
		return -Math.sin(windAngle);
	}

	public double windZ() {
		return Math.cos(windAngle);
	}

	/** Position in the year counted in stages, 0 to 12. */
	public double stages() {
		return year * 12;
	}

	void refreshDaylight() {
		daylight = Settings.DAY_LENGTH.on() ? Settings.at(Settings.DAYLIGHT, year) / 100.0 : 0.5;
	}

	public void refresh() {
		refreshDaylight();
	}
}