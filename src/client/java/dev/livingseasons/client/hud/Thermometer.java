package dev.livingseasons.client.hud;

import java.util.Locale;

import org.joml.Matrix3x2fStack;

import dev.livingseasons.LivingSeasons;
import dev.livingseasons.client.render.Colours;
import dev.livingseasons.settings.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/** A small glass thermometer with the body temperature. */
public final class Thermometer {
	private static final Identifier TEXTURE = LivingSeasons.id("textures/gui/thermometer.png");
	private static final int WIDTH = 11;
	private static final int HEIGHT = 32;
	/** The column of liquid inside the glass, in pixels of the texture. */
	private static final int TUBE_LEFT = 4;
	private static final int TUBE_WIDTH = 3;
	private static final int TUBE_TOP = 3;
	private static final int TUBE_BOTTOM = 22;
	private static final int GAP = 3;
	private static final double LOWEST = 33;
	private static final double HIGHEST = 41;

	private static final int BLUE = 0xFF3FA0E8;
	private static final int GREEN = 0xFF5BBF4A;
	private static final int ORANGE = 0xFFF0932B;
	private static final int RED = 0xFFD93A2B;

	private Thermometer() {
	}

	/** Celsius or Fahrenheit, as the player prefers. */
	public static String format(double celsius) {
		boolean fahrenheit = Settings.THERMOMETER_UNIT.whole() == 1;
		return String.format(Locale.ROOT, fahrenheit ? "%.1f°F" : "%.1f°C", fahrenheit ? celsius * 1.8 + 32 : celsius);
	}

	public static void draw(GuiGraphicsExtractor graphics) {
		Minecraft client = Minecraft.getInstance();
		if (!Settings.THERMOMETER.on() || !Senses.isFeeling(client.player)) {
			return;
		}
		double temperature = Senses.temperature();
		String text = format(temperature);
		Font font = client.font;
		float scale = (float) Settings.THERMOMETER_SCALE.get();
		int width = Math.round((WIDTH + GAP + font.width(text)) * scale);
		int height = Math.round(HEIGHT * scale);
		int anchor = Settings.THERMOMETER_ANCHOR.whole();
		boolean right = (anchor & 1) != 0;
		boolean bottom = (anchor & 2) != 0;
		int x = right ? graphics.guiWidth() - width - Settings.THERMOMETER_X.whole() : Settings.THERMOMETER_X.whole();
		int y = bottom ? graphics.guiHeight() - height - Settings.THERMOMETER_Y.whole() : Settings.THERMOMETER_Y.whole();
		x = Math.clamp(x, 0, Math.max(0, graphics.guiWidth() - width));
		y = Math.clamp(y, 0, Math.max(0, graphics.guiHeight() - height));
		int colour = colour(temperature);
		double danger = Senses.danger();
		if (danger > 0) {
			double beat = 0.5 + 0.5 * Math.sin(client.player.tickCount * (0.25 + 0.25 * danger));
			colour = Colours.mix(beat * 0.6, colour, 0xFFFFFFFF);
		}
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(scale, scale);
		// On the right-hand side the number goes to the left of the glass, so the glass always sits at the edge.
		int glass = right ? font.width(text) + GAP : 0;
		int tube = TUBE_BOTTOM - TUBE_TOP;
		int level = (int) Math.round(Math.clamp((temperature - LOWEST) / (HIGHEST - LOWEST), 0.05, 1.0) * tube);
		graphics.fill(glass + TUBE_LEFT, TUBE_BOTTOM - level, glass + TUBE_LEFT + TUBE_WIDTH, TUBE_BOTTOM + 1, colour);
		graphics.fill(glass + 2, TUBE_BOTTOM + 1, glass + 9, TUBE_BOTTOM + 8, colour);
		graphics.blit(GuiPipeline.TEXTURED, TEXTURE, glass, 0, 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT);
		graphics.text(font, text, right ? 0 : WIDTH + GAP, (HEIGHT - font.lineHeight) / 2 + 1, colour, true);
		pose.popMatrix();
	}

	/** Blue while cold, green while fine, orange while warm, red when it hurts. */
	private static int colour(double temperature) {
		double cold = Settings.COLD_MINING.threshold().get();
		double warm = Settings.HEAT_WALKING.threshold().get();
		double hot = Settings.HEAT_DAMAGE.threshold().get();
		if (temperature < cold + 0.5) {
			return Colours.mix((temperature - cold) / 0.5, BLUE, GREEN);
		}
		if (temperature < warm) {
			return Colours.mix((temperature - warm + 0.5) / 0.5, GREEN, ORANGE);
		}
		return Colours.mix((temperature - warm) / Math.max(0.1, hot - warm), ORANGE, RED);
	}
}