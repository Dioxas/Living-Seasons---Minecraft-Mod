package dev.livingseasons.client.render;

import java.util.Map;

import dev.livingseasons.season.Climate;
import dev.livingseasons.season.Curves;
import dev.livingseasons.season.Season;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.objects.Reference2FloatOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;

/** Grass turns fresh in spring, a little paler in summer, olive in autumn and dull in winter. */
public final class GrassTint {
	private static final int[] COLOURS = {0x74CB45, 0xB4BC50, 0xA08A48, 0x93926E};
	/** How far grass moves towards the colour of the season at its strongest. */
	private static final double[] REACH = {0.35, 0.25, 0.6, 0.55};
	private static final Map<Climate, Float> DRYNESS = Map.of(Climate.TEMPERATE, 0.9F, Climate.COLD, 0.5F, Climate.HOT, 1F,
			Climate.TROPICAL, 0.25F, Climate.OCEAN, 0.6F);
	/** How strongly each biome follows the seasons. Replaced as a whole, because mesh threads read it. */
	private static volatile Reference2FloatOpenHashMap<Biome> strengths = new Reference2FloatOpenHashMap<>();

	private GrassTint() {
	}

	/** 0 to 1: how far the given season's grass colour has set in. */
	static double amount(Season season, double stages) {
		double year = stages / 12;
		return switch (season) {
			case SPRING -> Curves.window(year, 0.3, 1.5, 2.6, 3.6);
			case SUMMER -> Curves.window(year, 3, 4.6, 5.8, 7);
			case AUTUMN -> Curves.window(year, 5.8, 7.2, 8.6, 9.6);
			case WINTER -> Curves.window(year, 8.6, 9.6, 11.5, 13);
		};
	}

	static void learn(ClientLevel level) {
		Reference2FloatOpenHashMap<Biome> found = new Reference2FloatOpenHashMap<>();
		level.registryAccess().lookupOrThrow(Registries.BIOME).listElements().forEach(biome -> found.put(biome.value(), strength(biome)));
		strengths = found;
	}

	private static float strength(Holder<Biome> biome) {
		float dry = DRYNESS.get(Climate.behaviour(biome));
		if (biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_TAIGA)) {
			dry *= 0.6F;
		}
		return dry;
	}

	public static int apply(Biome biome, int colour) {
		if (!LeafState.active) {
			return colour;
		}
		float strength = strengths.getFloat(biome);
		if (strength <= 0) {
			return colour;
		}
		double scale = Settings.GRASS_TINT.get() / 100;
		int result = colour;
		for (Season season : Season.ALL) {
			double amount = amount(season, LeafState.stages) * REACH[season.ordinal()] * scale;
			if (amount > 0) {
				// Fresh spring grass has nothing to do with drought, so every biome shows it alike.
				result = Colours.mix(season == Season.SPRING ? amount : amount * strength, result, COLOURS[season.ordinal()]);
			}
		}
		return result;
	}
}