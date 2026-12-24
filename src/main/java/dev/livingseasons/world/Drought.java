package dev.livingseasons.world;

import dev.livingseasons.season.Calendar;
import dev.livingseasons.season.Climate;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

/** After a long time without rain in summer, meltwater ponds shrink and farmland away from water dries out. */
public final class Drought {
	private static final double SHRINK_PER_DAY = 0.8;
	private static final int VANILLA_REACH = 4;
	private static final BlockPos.MutableBlockPos SIDE = new BlockPos.MutableBlockPos();

	private Drought() {
	}

	static boolean isDry() {
		return Settings.DROUGHT.on() && SeasonView.SERVER.dryTicks > Settings.DROUGHT_DAYS.get() * Calendar.TICKS_PER_DAY;
	}

	/** Only water that came from melted snow can disappear. Ponds shrink from the edge. */
	static void evaporate(ServerLevel level, LevelChunk chunk, BlockPos pos, double days, RandomSource random) {
		if (!Settings.DROUGHT_PONDS.on() || !isDry() || random.nextDouble() >= SHRINK_PER_DAY * days) {
			return;
		}
		Tracked tracked = chunk.getAttached(Tracked.TYPE);
		if (tracked == null || !tracked.has(Tracked.WATER, pos)) {
			return;
		}
		boolean edge = false;
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			edge |= level.getFluidState(SIDE.setWithOffset(pos, direction)).isEmpty();
		}
		if (edge) {
			tracked.put(Tracked.WATER, pos, 0);
			Edits.set(level, pos, Blocks.AIR.defaultBlockState());
			chunk.markUnsaved();
		}
	}

	/** Replaces vanilla's "is there water within four blocks" for farmland while the drought lasts. */
	public static boolean reachesFarmland(LevelReader reader, BlockPos pos, boolean vanilla) {
		if (!vanilla || !(reader instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || !Settings.DROUGHT_FARMLAND.on() || !isDry()) {
			return vanilla;
		}
		double air = Climate.airTemperature(SeasonView.SERVER.year, level.getBiome(pos), pos.getY(), level.getSeaLevel());
		int reach = Settings.DROUGHT_FARM_WATER.whole();
		if (air <= Settings.DROUGHT_WARM.get() || reach >= VANILLA_REACH) {
			return true;
		}
		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-reach, 0, -reach), pos.offset(reach, 1, reach))) {
			if (level.getFluidState(near).is(FluidTags.WATER)) {
				return true;
			}
		}
		return false;
	}
}
