package dev.livingseasons.season;

import dev.livingseasons.net.SeasonPayload;
import dev.livingseasons.settings.Settings;
import dev.livingseasons.world.Turns;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.WeatherData;

/** Advances the calendar, the wind and the weather once per server tick and tells the clients. */
public final class SeasonServer {
	private static final int SYNC_INTERVAL = 40;
	private static final int WEATHER_INTERVAL = 20;
	/** Average length of a vanilla rain shower in ticks. */
	private static final int HOLD = 24000;

	private static int counter;
	/** Shortest real time between two regular updates, for servers that run faster than 20 ticks per second. */
	private static final long SYNC_NANOS = 250_000_000;
	private static boolean syncNow;
	private static boolean dateChanged;
	private static long lastSync;

	private SeasonServer() {
	}

	public static void start(MinecraftServer server) {
		SeasonState state = SeasonState.get(server);
		state.calendar.setDaysPerSeason(Settings.SEASON_LENGTH.whole());
		publish(state, 0);
	}

	public static void requestSync() {
		syncNow = true;
	}

	/** The date was set by hand, so the world has to jump to it as well. */
	public static void dateChanged() {
		dateChanged = true;
		syncNow = true;
	}

	public static void tick(MinecraftServer server) {
		SeasonState state = SeasonState.get(server);
		ServerLevel overworld = server.overworld();
		boolean[] enabled = new boolean[4];
		for (int i = 0; i < 4; i++) {
			enabled[i] = Settings.SEASON_ENABLED[i].on();
		}
		state.calendar.setDaysPerSeason(Settings.SEASON_LENGTH.whole());
		long now = overworld.getOverworldClockTime();
		long elapsed = state.clock < 0 ? 0 : Calendar.elapsed(state.clock, now);
		state.clock = now;
		if (elapsed > 0 && !Settings.FREEZE_SEASON.on()) {
			Stage before = state.calendar.stage();
			state.calendar.advance(elapsed, enabled);
			syncNow |= before != state.calendar.stage();
		} else {
			state.calendar.advance(0, enabled);
		}
		// Also grows while the daylight cycle is off, because fires cool down and bags thaw all the same.
		state.total += Math.max(1, elapsed);
		if (elapsed > WEATHER_INTERVAL) {
			syncNow = true;
		}
		tickWind(state, overworld);
		if (counter % WEATHER_INTERVAL == 0) {
			tickWeather(state, overworld);
		}
		state.dryTicks = overworld.isRaining() ? 0 : state.dryTicks + elapsed;
		state.setDirty();
		publish(state, overworld.getGameTime());
		if (dateChanged || elapsed > Calendar.TICKS_PER_DAY) {
			dateChanged = false;
			Turns.dateChanged();
		}
		long time = System.nanoTime();
		if (++counter % SYNC_INTERVAL == 0 && time - lastSync > SYNC_NANOS || syncNow) {
			syncNow = false;
			lastSync = time;
			SeasonPayload payload = SeasonPayload.of(SeasonView.SERVER);
			for (var player : PlayerLookup.all(server)) {
				ServerPlayNetworking.send(player, payload);
			}
		}
	}

	private static void publish(SeasonState state, long time) {
		SeasonView view = SeasonView.SERVER;
		Calendar calendar = state.calendar;
		view.year = calendar.yearProgress();
		view.stage = calendar.stage().ordinal();
		view.day = calendar.dayInSeason();
		view.daysPerSeason = calendar.daysPerSeason();
		view.toNextStage = calendar.ticksToNextStage();
		view.toNextSeason = calendar.ticksToNextSeason();
		view.windAngle = state.windAngle;
		view.windSpeed = windSpeed(state, time);
		view.blizzard = state.blizzard;
		view.dryTicks = state.dryTicks;
		view.total = state.total;
		view.refresh();
	}

	/** Slow drift plus gusts made of two waves with unrelated periods. */
	private static double windSpeed(SeasonState state, long time) {
		if (!Settings.WIND.on()) {
			return 0;
		}
		double gust = 0.5 * Math.sin(time * 0.021) * Math.sin(time * 0.0073 + 1.7);
		double speed = state.windStrength * (1 + gust * Settings.WIND_GUSTS.get());
		if (state.blizzard) {
			speed += 0.7 * Settings.BLIZZARD_STRENGTH.get();
		}
		return Math.max(0, speed) * Settings.WIND_STRENGTH.get();
	}

	private static void tickWind(SeasonState state, ServerLevel level) {
		RandomSource random = level.getRandom();
		if (--state.windTimer <= 0) {
			int average = (int) (Settings.WIND_CHANGE.get() * 1200);
			state.windTimer = average / 2 + random.nextInt(Math.max(1, average));
			state.windTargetAngle = state.windAngle + (random.nextDouble() - 0.5) * Math.PI * 1.2;
			state.windTargetStrength = 0.15 + random.nextDouble() * 0.85;
		}
		state.windAngle += (state.windTargetAngle - state.windAngle) * 0.002;
		state.windStrength += (state.windTargetStrength - state.windStrength) * 0.002;
	}

	/**
	 * Decides when showers start. Vanilla still counts down the shower itself, so /weather keeps working; between
	 * showers its own countdown is held back.
	 */
	private static void tickWeather(SeasonState state, ServerLevel level) {
		WeatherData weather = level.getWeatherData();
		if (!weather.isRaining()) {
			state.blizzard = false;
		}
		if (!Settings.WEATHER.on() || !level.getGameRules().get(GameRules.ADVANCE_WEATHER)) {
			return;
		}
		if (weather.isRaining() || weather.getClearWeatherTime() > 0) {
			return;
		}
		weather.setRainTime(HOLD);
		weather.setThunderTime(HOLD);
		RandomSource random = level.getRandom();
		double year = SeasonView.SERVER.year;
		double share = Settings.at(Settings.RAIN, year) / 100.0;
		int rainLength = (int) (Settings.RAIN_MINUTES.get() * 1200);
		double chance = share >= 1 ? 1 : share / (1 - share) * WEATHER_INTERVAL / rainLength;
		if (random.nextDouble() < chance) {
			int length = rainLength / 2 + random.nextInt(rainLength);
			startRain(state, level, length, random.nextDouble() * 100 < Settings.at(Settings.THUNDER, year),
					random.nextDouble() * 100 < Settings.BLIZZARD_CHANCE.get());
		}
	}

	/** Starts a shower. A blizzard only forms while snow reaches the lowlands. */
	public static void startRain(SeasonState state, ServerLevel level, int length, boolean thunder, boolean blizzard) {
		WeatherData weather = level.getWeatherData();
		weather.setClearWeatherTime(0);
		weather.setRaining(true);
		weather.setRainTime(length);
		weather.setThundering(thunder);
		weather.setThunderTime(thunder ? length : HOLD + length);
		state.blizzard = blizzard && Settings.BLIZZARDS.on()
				&& Settings.at(Settings.AIR_TEMPERATURE, SeasonView.SERVER.year) < Settings.SNOW_BELOW.get();
		syncNow = true;
	}

	public static boolean isSeasonal(Level level) {
		return level.dimension() == Level.OVERWORLD;
	}
}