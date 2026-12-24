package dev.livingseasons.client.hud;

import dev.livingseasons.LivingSeasons;
import dev.livingseasons.body.Body;
import dev.livingseasons.body.BodyModel;
import dev.livingseasons.client.render.Colours;
import dev.livingseasons.season.Curves;
import dev.livingseasons.settings.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

/** What cold and heat do to the player's sight: frost, tunnel vision, grain and dizziness. */
public final class Senses {
	private static final Identifier FROST = LivingSeasons.id("textures/misc/frost.png");
	private static final Identifier TUNNEL = LivingSeasons.id("textures/misc/tunnel_vision.png");
	private static final Identifier GRAIN = LivingSeasons.id("textures/misc/grain.png");
	private static final int GRAIN_SIZE = 128;
	/** One spell of dizziness, in ticks, when heat is just past its threshold. It comes faster as the heat grows. */
	private static final double SPELL = 300;
	private static final double FOLLOW = 0.08;

	private static double temperature = 37;
	private static double phase;
	/** 0 between two dizzy spells, 1 at the height of one. */
	private static double wave;
	private static float dizziness;
	private static final RandomSource RANDOM = RandomSource.create();

	private Senses() {
	}

	/** The body temperature the player's client knows, changing smoothly. */
	public static double temperature() {
		return temperature;
	}

	public static boolean isFeeling(LocalPlayer player) {
		return player != null && Settings.BODY.on() && !player.isCreative() && !player.isSpectator() && player.isAlive();
	}

	public static float dizziness() {
		return dizziness;
	}

	/** 0 while safe, up to 1 at the point of collapse. */
	public static double danger() {
		if (!isFeeling(Minecraft.getInstance().player)) {
			return 0;
		}
		return Math.max(BodyModel.severity(Settings.COLD_DAMAGE, temperature, true), BodyModel.severity(Settings.HEAT_DAMAGE, temperature, false));
	}

	public static void tick(Minecraft client) {
		double normal = Settings.BODY_NORMAL.get();
		double now = isFeeling(client.player) ? client.player.getAttachedOrElse(Body.SHOWN, (float) normal) : normal;
		temperature += (now - temperature) * FOLLOW;
		if (Math.abs(now - temperature) < 0.005) {
			temperature = now;
		}
		double heat = Math.max(0, temperature - normal);
		phase = heat > 0 ? phase + (1 + heat / 2) / SPELL : 0;
		phase -= Math.floor(phase);
		wave = Curves.ramp(Math.sin((phase - 0.25) * Math.PI * 2), -0.1, 0.8);
		dizziness = (float) (strength(Settings.HEAT_NAUSEA) * wave);
	}

	/** How strongly one of the heat visuals is felt, without the waves. */
	private static double strength(Settings.Effect effect) {
		if (!Settings.HEAT_VISUALS.on() || !isFeeling(Minecraft.getInstance().player)) {
			return 0;
		}
		return BodyModel.severity(effect, temperature, false) * effect.strength().get() / 100 * Settings.HEAT_VISUALS_STRENGTH.get() / 100;
	}

	public static void draw(GuiGraphicsExtractor graphics) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (!isFeeling(player)) {
			return;
		}
		if (temperature < Settings.COLD_MINING.threshold().get()) {
			double from = Settings.COLD_MINING.threshold().get();
			double worst = Math.min(from - 0.1, Settings.COLD_IMMOBILE.threshold().get());
			double frost = Math.clamp((from - temperature) / (from - worst), 0.0, 1.0);
			stretch(graphics, FROST, (0.15 + 0.85 * frost) * Settings.FROST_OVERLAY.get() / 100);
		}
		double tunnel = strength(Settings.HEAT_TUNNEL);
		if (tunnel > 0) {
			stretch(graphics, TUNNEL, tunnel * (0.25 + 0.75 * wave));
		}
		double grain = strength(Settings.HEAT_GRAIN) * wave;
		if (grain > 0.01) {
			// The same small picture, moved somewhere else in every frame.
			int width = graphics.guiWidth();
			int height = graphics.guiHeight();
			graphics.blit(GuiPipeline.TEXTURED, GRAIN, 0, 0, RANDOM.nextInt(GRAIN_SIZE), RANDOM.nextInt(GRAIN_SIZE), width, height, GRAIN_SIZE, GRAIN_SIZE,
					Colours.alpha(0xFFFFFF, grain * 0.5));
		}
	}

	private static void stretch(GuiGraphicsExtractor graphics, Identifier texture, double alpha) {
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		if (alpha > 0.004) {
			graphics.blit(GuiPipeline.TEXTURED, texture, 0, 0, 0, 0, width, height, width, height, Colours.alpha(0xFFFFFF, alpha));
		}
	}
}