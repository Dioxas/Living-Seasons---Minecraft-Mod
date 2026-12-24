package dev.livingseasons.client;

import dev.livingseasons.client.hud.Senses;
import dev.livingseasons.client.particle.Ambience;
import dev.livingseasons.client.render.LeafState;
import dev.livingseasons.client.render.Meshes;
import dev.livingseasons.season.Climate;
import dev.livingseasons.season.Curves;
import dev.livingseasons.season.Foliage;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;

/** The season as the player sees it: the server's numbers, smoothed so that nothing jumps when a packet arrives. */
public final class ClientSeason {
	private static final double WIND_FOLLOW = 0.05;
	private static final double WEATHER_FOLLOW = 0.02;
	private static ClientLevel level;
	private static double windX;
	private static double windZ = 1;
	private static double windSpeed;
	private static double blizzard;

	private ClientSeason() {
	}

	/** The wind the player is standing in, changing smoothly. */
	public static double windX() {
		return windX;
	}

	public static double windZ() {
		return windZ;
	}

	public static double windSpeed() {
		return windSpeed;
	}

	/** 0 to 1: how much of a blizzard rages around the player. Falls when they step indoors. */
	public static double blizzard() {
		return blizzard;
	}

	static void tick(Minecraft client) {
		if (client.level != level) {
			level = client.level;
			blizzard = 0;
			Ambience.changeLevel();
			SeasonFog.changeLevel();
			if (level != null) {
				LeafState.active = false;
				Meshes.changeLevel(level);
			}
		}
		if (level == null || client.player == null || client.isPaused()) {
			return;
		}
		SeasonView view = SeasonView.CLIENT;
		view.total++;
		windX += (view.windX() - windX) * WIND_FOLLOW;
		windZ += (view.windZ() - windZ) * WIND_FOLLOW;
		windSpeed += (view.windSpeed - windSpeed) * WIND_FOLLOW;
		blizzard += (blizzardHere(client, view) - blizzard) * WEATHER_FOLLOW;
		Meshes.tick(client, level);
		SeasonFog.tick(client, level);
		Senses.tick(client);
		Ambience.tick(client, level);
		SeasonSounds.tick(client);
	}

	private static double blizzardHere(Minecraft client, SeasonView view) {
		if (!view.blizzard || level.dimension() != Level.OVERWORLD || !level.isRaining()) {
			return 0;
		}
		BlockPos eyes = BlockPos.containing(client.player.getEyePosition());
		if (!Climate.isSnowing(view.year, level.getBiome(eyes), eyes, level.getSeaLevel())) {
			return 0;
		}
		return Math.clamp((level.getBrightness(LightLayer.SKY, eyes) - 6) / 8.0, 0.0, 1.0);
	}

	/** Rabbits and foxes change their coat one after the other, and only where it gets cold. */
	public static boolean hasWhiteCoat(Entity animal) {
		if (!Settings.ANIMALS.on() || !Settings.WHITE_COATS.on() || !LeafState.active || !Climate.behaviour(animal.level().getBiome(animal.blockPosition())).canSnow()) {
			return false;
		}
		double winter = Curves.window(SeasonView.CLIENT.year, 8.6, 9.8, 11.4, 12.4);
		return winter > Foliage.random((int) animal.getUUID().getMostSignificantBits(), 3, (int) animal.getUUID().getLeastSignificantBits());
	}
}