package dev.livingseasons.client.render;

import dev.livingseasons.season.Foliage;
import dev.livingseasons.season.Season;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.Settings;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;

/**
 * The date that chunk meshes are built with. It stands still while a rebuild pass is running, so all meshes of one pass
 * agree with each other. Meshes are built on worker threads, which is why every field is volatile.
 */
public final class LeafState {
	/** One full change of colour happens in this many visible steps. */
	private static final int STEPS = 32;
	private static final double[] ALTITUDES = {0, 0.33, 0.66, 1};

	/** Position in the year in stages, 0 to 12. */
	public static volatile double stages = 4;
	public static volatile int seaLevel = 63;
	/** False outside the Overworld, where nothing changes. */
	public static volatile boolean active;

	private LeafState() {
	}

	static void take(ClientLevel level) {
		stages = SeasonView.CLIENT.stages();
		seaLevel = level.getSeaLevel();
		active = level.dimension() == Level.OVERWORLD;
	}

	/** Changes whenever leaves or grass should look visibly different from the last time. */
	static long signature(double stages) {
		long h = 17;
		for (double altitude : ALTITUDES) {
			h = h * 131 + step(Foliage.colour(stages, altitude));
			h = h * 131 + (Settings.LEAF_BARE.on() ? step(Foliage.fallen(stages, altitude)) : 0);
			h = h * 131 + (Settings.LEAF_BARE.on() ? step(Foliage.regrown(stages, altitude)) : 0);
			h = h * 131 + step(Foliage.blossom(stages, altitude));
			h = h * 131 + step(Foliage.youth(stages, altitude));
		}
		for (Season season : Season.ALL) {
			h = h * 131 + step(GrassTint.amount(season, stages));
		}
		for (Setting setting : new Setting[] {Settings.LEAF_EVERGREEN, Settings.BLOSSOM_CHANCE, Settings.GRASS_TINT, Settings.LEAF_MOUNTAIN}) {
			h = h * 131 + setting.whole();
		}
		return h;
	}

	private static int step(double value) {
		return (int) Math.round(value * STEPS);
	}
}