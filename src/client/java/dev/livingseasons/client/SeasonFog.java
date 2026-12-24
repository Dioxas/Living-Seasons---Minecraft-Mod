package dev.livingseasons.client;

import dev.livingseasons.body.Body;
import dev.livingseasons.season.Calendar;
import dev.livingseasons.season.Curves;
import dev.livingseasons.season.DayLength;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;

/** Autumn morning fog in valleys and near rivers, and the white wall of a blizzard. */
public final class SeasonFog {
	private static final double FOLLOW = 0.01;
	/** Morning fog lies at most this many blocks above sea level. */
	private static final int VALLEY = 14;
	private static final float MORNING_SIGHT = 56;
	private static final float SNOW_WHITE = 0.86F;
	private static final float MIST_WHITE = 0.80F;
	private static double morning;

	private SeasonFog() {
	}

	static void changeLevel() {
		morning = 0;
	}

	static void tick(Minecraft client, ClientLevel level) {
		morning += (morningHere(level, client.player.blockPosition()) - morning) * FOLLOW;
	}

	/** How foggy the morning is here, 0 to 1. */
	private static double morningHere(ClientLevel level, BlockPos pos) {
		if (level.dimension() != Level.OVERWORLD || !Settings.WEATHER.on()) {
			return 0;
		}
		SeasonView view = SeasonView.CLIENT;
		double season = Curves.window(view.year, 5.8, 6.8, 9, 10);
		if (season <= 0 || level.getBrightness(LightLayer.SKY, pos) < 8) {
			return 0;
		}
		double time = DayLength.remap(Math.floorMod(level.getOverworldClockTime(), (long) Calendar.TICKS_PER_DAY), view.daylight) / 1000;
		// The hours around sunrise, which is 0 and 24 on Minecraft's clock.
		double hour = time > 12 ? time - 24 : time;
		double dawn = Math.min(Curves.ramp(hour, -2.5, -0.5), 1 - Curves.ramp(hour, 1.5, 3.5));
		double low = 1 - Curves.ramp(pos.getY(), level.getSeaLevel() + VALLEY / 2.0, level.getSeaLevel() + VALLEY);
		return season * dawn * (level.getBiome(pos).is(BiomeTags.IS_RIVER) ? Math.max(low, 0.6) : low * 0.8);
	}

	/** Runs on the render thread, right after vanilla has set up its own fog. */
	public static void apply(FogData fog, ClientLevel level, float renderDistance) {
		double strength = Settings.FOG.get() / 100;
		double mist = morning * strength;
		double storm = ClientSeason.blizzard() * strength;
		if (mist > 0.01) {
			thicken(fog, mist, 2, Math.min(MORNING_SIGHT, renderDistance), renderDistance);
			whiten(fog, mist * 0.5, MIST_WHITE * brightness(level));
		}
		if (storm > 0.01) {
			thicken(fog, storm, 0, Settings.BLIZZARD_VISIBILITY.whole(), renderDistance);
			whiten(fog, storm * 0.8, SNOW_WHITE * brightness(level));
		}
	}

	private static float brightness(ClientLevel level) {
		return (float) (0.12 + 0.88 * Body.sunlight(level));
	}

	private static void thicken(FogData fog, double amount, float start, float end, float renderDistance) {
		// Fog is felt as 1 / distance, so the change is blended that way too. Otherwise the last bit would do all the work.
		float from = Math.min(fog.environmentalEnd, renderDistance);
		float to = Math.min(from, end);
		float now = (float) (1 / Curves.lerp(amount, 1 / from, 1 / to));
		fog.environmentalStart = (float) Curves.lerp(amount, Math.min(fog.environmentalStart, from), start);
		fog.environmentalEnd = now;
		fog.skyEnd = Math.min(fog.skyEnd, now);
		fog.cloudEnd = Math.min(fog.cloudEnd, now * 2);
	}

	private static void whiten(FogData fog, double amount, float brightness) {
		float t = (float) amount;
		fog.color.x += (brightness * 0.96F - fog.color.x) * t;
		fog.color.y += (brightness * 0.98F - fog.color.y) * t;
		fog.color.z += (brightness - fog.color.z) * t;
	}
}