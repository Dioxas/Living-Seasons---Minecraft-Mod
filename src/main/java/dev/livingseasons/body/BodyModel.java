package dev.livingseasons.body;

import dev.livingseasons.settings.Settings;

/**
 * The arithmetic of body temperature, free of Minecraft classes. The surroundings give a target temperature and a
 * speed; the body moves towards that target.
 */
public final class BodyModel {
	/** What a player's surroundings are like. Reused between calls. */
	public static final class Surroundings {
		/** Air temperature by day, without the drop at night. */
		public double airByDay = 15;
		/** Air temperature right now, including night and rain. */
		public double air = 15;
		public boolean night;
		public boolean blizzard;
		/** Standing in direct sunlight. */
		public boolean sun;
		public boolean water;
		public boolean room;
		public boolean roomHeated;
		public boolean cooled;
		/** Deep underground or in another dimension: nothing affects the body here. */
		public boolean neutral;
		public boolean buried;
		public boolean freezing;
		public boolean hat;
		/** Outside Mid and Late Winter in a mild climate the cold slows people down but does not kill them. */
		public boolean mildSeason;
		public int sources;
		public int armourPieces;
	}

	// Calibration of "speed 1": degrees per second in the situations the design describes.
	/** 37.0 to 34.0 in five minutes on a Mid Winter day. */
	private static final double COOLING = 3.0 / 300;
	/** However mild the cold, a body that cools loses at least one degree in two minutes. */
	private static final double SLOWEST_COOLING = 1.0 / 120 / COOLING;
	/** 37.0 to 40.0 in eight minutes in the midday sun of Mid Summer. */
	private static final double HEATING = 3.0 / 480;
	/** Three degrees in one minute. */
	private static final double RECOVERY = 3.0 / 60;
	/** Degrees of body temperature lost per degree of cold, and gained per degree of heat. */
	private static final double COLD_WEIGHT = 0.3;
	private static final double HEAT_WEIGHT = 2;
	private static final double LOWEST = 28;
	private static final double HIGHEST = 43;

	private BodyModel() {
	}

	/** The body temperature after the given number of seconds in these surroundings. */
	public static double step(double now, Surroundings s, double seconds) {
		double normal = Settings.BODY_NORMAL.get();
		double recovery = RECOVERY * Settings.BODY_RECOVERY_SPEED.get() * seconds;
		double target = target(s);
		if (now < normal && target > now) {
			return Math.min(Math.min(target, normal), now + recovery);
		}
		if (now > normal && target < now) {
			return Math.max(Math.max(target, normal), now - recovery);
		}
		if (target < now) {
			return Math.max(target, now - coolingSpeed(s) * seconds);
		}
		return Math.min(target, now + heatingSpeed(s, target - normal) * seconds);
	}

	/** Where the body temperature settles if the player stays here. */
	public static double target(Surroundings s) {
		double normal = Settings.BODY_NORMAL.get();
		if (s.neutral) {
			return normal;
		}
		if (Settings.BODY_HEAT.on() && !s.cooled) {
			double hot = normal;
			double heat = s.air - (s.sun ? 0 : Settings.BODY_SHADE.get()) - (s.water ? Settings.BODY_WATER.get() : 0) - Settings.BODY_COMFORT_HIGH.get();
			if (heat > 0) {
				hot = Math.min(HIGHEST, normal + heat * HEAT_WEIGHT);
				if (!s.sun) {
					hot = Math.min(hot, Math.max(normal, Settings.BODY_HOT_ROOM.get()));
				}
			}
			if (Settings.HEAT_OVERHEAT.on() && s.sources >= Settings.HEAT_OVERHEAT_FROM.whole()) {
				hot = Math.max(hot, normal + Settings.HEAT_OVERHEAT_STEP.get() * (s.sources - Settings.HEAT_OVERHEAT_FROM.whole() + 1));
			}
			if (hot > normal) {
				return hot;
			}
		}
		double cold = Settings.BODY_COMFORT_LOW.get() - s.air;
		if (cold <= 0 || !Settings.BODY_COLD.on() || s.roomHeated || s.sources >= Settings.HEAT_NEEDED.whole()) {
			return normal;
		}
		double target = Math.max(LOWEST, normal - cold * COLD_WEIGHT);
		if (s.sources > 0) {
			target = Math.max(target, Settings.HEAT_ONE_SOURCE.get());
		}
		if (s.mildSeason && !s.buried) {
			target = Math.max(target, Settings.BODY_GRACE.get());
		}
		return Math.min(target, normal);
	}

	private static double coolingSpeed(Surroundings s) {
		double reference = Settings.BODY_COMFORT_LOW.defaultValue - Settings.AIR_TEMPERATURE[3].defaultValue;
		double speed = COOLING * Math.clamp((Settings.BODY_COMFORT_LOW.get() - s.airByDay) / reference, SLOWEST_COOLING, 2.5) * Settings.BODY_COOLING_SPEED.get();
		if (s.night) {
			speed *= Settings.BODY_NIGHT_COOLING.get();
		}
		if (s.blizzard && !s.room) {
			speed *= Settings.BODY_BLIZZARD_COOLING.get();
		}
		if (s.freezing) {
			speed *= Settings.BODY_FREEZING_COOLING.get();
		}
		if (s.buried) {
			speed *= Settings.AVALANCHE_BURY_COOLING.get();
		}
		if (s.room) {
			speed *= Settings.BODY_ROOM_COOLING.get();
		}
		if (Settings.HEAT_ARMOUR.on()) {
			speed *= 1 - s.armourPieces * Settings.HEAT_ARMOUR_PIECE.get() / 100;
		}
		return speed;
	}

	private static double heatingSpeed(Surroundings s, double above) {
		// Plains reach +2 degrees of heat at midday, deserts +17 and heat up twice as fast.
		double speed = HEATING * Math.clamp(0.87 + above / HEAT_WEIGHT / 15, 0.5, 3.0) * Settings.BODY_HEATING_SPEED.get();
		double heat = s.air - Settings.BODY_COMFORT_HIGH.get();
		if (heat > 0 && s.sun) {
			speed = HEATING * Math.clamp(0.87 + heat / 15, 0.5, 3.0) * Settings.BODY_HEATING_SPEED.get();
		}
		return s.hat && s.sun ? speed * Settings.HAT_HEATING.get() : speed;
	}

	/** 0 before the threshold, then growing smoothly to 1 at the point where the player collapses. */
	public static double severity(Settings.Effect effect, double temperature, boolean cold) {
		if (!effect.active(temperature, cold)) {
			return 0;
		}
		double from = effect.threshold().get();
		double worst = (cold ? Settings.COLD_IMMOBILE : Settings.HEAT_IMMOBILE).threshold().get();
		double span = cold ? from - worst : worst - from;
		if (span <= 0) {
			return 1;
		}
		double gone = Math.clamp((cold ? from - temperature : temperature - from) / span, 0.0, 1.0);
		return 0.25 + 0.75 * gone;
	}
}
