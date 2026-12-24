package dev.livingseasons.client;

import dev.livingseasons.client.hud.Senses;
import dev.livingseasons.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** The howl of a blizzard and the heartbeat of a player in danger. Everything else is played by the server. */
public final class SeasonSounds {
	private static final double AUDIBLE = 0.03;
	private static Howl howl;
	private static int nextBeat;

	private SeasonSounds() {
	}

	/** One looping sound that follows the strength of the storm and ends with it. */
	private static final class Howl extends AbstractTickableSoundInstance {
		Howl() {
			super(ModSounds.BLIZZARD, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
			looping = true;
			relative = true;
			attenuation = SoundInstance.Attenuation.NONE;
			volume = 0.01F;
		}

		@Override
		public void tick() {
			double storm = Minecraft.getInstance().level == null ? 0 : ClientSeason.blizzard();
			if (storm < AUDIBLE) {
				stop();
				return;
			}
			volume = (float) Math.min(1, storm * (0.5 + 0.35 * ClientSeason.windSpeed()));
			pitch = (float) (0.9 + 0.15 * Math.min(2, ClientSeason.windSpeed()));
		}
	}

	static void tick(Minecraft client) {
		if (ClientSeason.blizzard() > AUDIBLE * 2 && (howl == null || howl.isStopped() || !client.getSoundManager().isActive(howl))) {
			howl = new Howl();
			client.getSoundManager().play(howl);
		}
		double danger = Senses.danger();
		if (danger <= 0) {
			nextBeat = 0;
		} else if (--nextBeat <= 0) {
			nextBeat = (int) (34 - 14 * danger);
			client.level.playPlayerSound(ModSounds.HEARTBEAT, SoundSource.PLAYERS, (float) (0.25 + 0.55 * danger), 1);
		}
	}
}