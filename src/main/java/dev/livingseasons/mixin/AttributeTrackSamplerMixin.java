package dev.livingseasons.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.livingseasons.season.DayLength;
import dev.livingseasons.season.SeasonView;
import net.minecraft.core.Holder;
import net.minecraft.world.timeline.AttributeTrackSampler;
import net.minecraft.world.clock.ClockManager;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Seasonal day length. Sky light, sun angle, monsters, beds and villagers all sample the time of day here, so one
 * change keeps them in agreement. There is no event for it.
 */
@Mixin(AttributeTrackSampler.class)
public class AttributeTrackSamplerMixin {
	@Shadow
	@Final
	private Holder<WorldClock> clock;
	@Shadow
	@Final
	private ClockManager clockManager;

	@ModifyExpressionValue(method = {"sampleArgument", "applyTimeBased"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/clock/ClockInstance;totalTicks()J"))
	private long livingSeasons$remapDay(long ticks) {
		if (!clock.is(WorldClocks.OVERWORLD)) {
			return ticks;
		}
		double daylight = (clockManager instanceof ServerClockManager ? SeasonView.SERVER : SeasonView.CLIENT).daylight;
		return daylight == 0.5 ? ticks : DayLength.remapAbsolute(ticks, daylight);
	}
}