package dev.livingseasons.season;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.livingseasons.LivingSeasons;
import dev.livingseasons.settings.Settings;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Calendar, wind and weather memory of one world. */
public final class SeasonState extends SavedData {
	private record Packed(int season, long ticks, long year, int days, long clock, long total, double windAngle, double windStrength,
			boolean blizzard, long dry) {
	}

	private static final Codec<Packed> PACKED = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("season").forGetter(Packed::season),
			Codec.LONG.fieldOf("season_ticks").forGetter(Packed::ticks),
			Codec.LONG.optionalFieldOf("year", 0L).forGetter(Packed::year),
			Codec.INT.optionalFieldOf("days_per_season", 18).forGetter(Packed::days),
			Codec.LONG.optionalFieldOf("clock", -1L).forGetter(Packed::clock),
			Codec.LONG.optionalFieldOf("total_ticks", 0L).forGetter(Packed::total),
			Codec.DOUBLE.optionalFieldOf("wind_angle", 0.0).forGetter(Packed::windAngle),
			Codec.DOUBLE.optionalFieldOf("wind_strength", 0.5).forGetter(Packed::windStrength),
			Codec.BOOL.optionalFieldOf("blizzard", false).forGetter(Packed::blizzard),
			Codec.LONG.optionalFieldOf("dry_ticks", 0L).forGetter(Packed::dry)
	).apply(i, Packed::new));

	public static final Codec<SeasonState> CODEC = PACKED.xmap(SeasonState::unpack, SeasonState::pack);
	// Fabric API accepts a null data fixer for modded saved data.
	public static final SavedDataType<SeasonState> TYPE = new SavedDataType<>(LivingSeasons.id("seasons"), SeasonState::new, CODEC, null);

	public final Calendar calendar;
	/** Last reading of the world clock, or -1 before the first tick. */
	public long clock = -1;
	/** Calendar ticks since the world began. It only grows, so chunks use it to see how long they were unloaded. */
	public long total;
	public double windAngle = Math.random() * Math.PI * 2;
	public double windStrength = 0.5;
	public double windTargetAngle = windAngle;
	public double windTargetStrength = 0.5;
	public int windTimer;
	public boolean blizzard;
	public long dryTicks;

	public SeasonState() {
		calendar = new Calendar(Settings.SEASON_LENGTH.whole());
		calendar.restore(Settings.START_SEASON.whole(), 0, 0);
	}

	private SeasonState(int days) {
		calendar = new Calendar(days);
	}

	private static SeasonState unpack(Packed p) {
		SeasonState state = new SeasonState(p.days);
		state.calendar.restore(p.season, p.ticks, p.year);
		state.clock = p.clock;
		state.total = Math.max(0, p.total);
		state.windAngle = p.windAngle;
		state.windTargetAngle = p.windAngle;
		state.windStrength = p.windStrength;
		state.windTargetStrength = p.windStrength;
		state.blizzard = p.blizzard;
		state.dryTicks = Math.max(0, p.dry);
		return state;
	}

	private Packed pack() {
		return new Packed(calendar.season().ordinal(), calendar.ticksInSeason(), calendar.year(), calendar.daysPerSeason(), clock, total,
				windAngle, windStrength, blizzard, dryTicks);
	}

	public static SeasonState get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}
}