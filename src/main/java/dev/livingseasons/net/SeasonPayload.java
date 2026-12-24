package dev.livingseasons.net;

import dev.livingseasons.LivingSeasons;
import dev.livingseasons.season.SeasonView;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Season, wind and weather, sent every two seconds and on every change of stage. */
public record SeasonPayload(double year, int stage, int day, int days, long nextStage, long nextSeason, float windAngle, float windSpeed,
		boolean blizzard, long dry, long total) implements CustomPacketPayload {
	public static final Type<SeasonPayload> TYPE = new Type<>(LivingSeasons.id("season"));
	public static final StreamCodec<FriendlyByteBuf, SeasonPayload> CODEC = CustomPacketPayload.codec(SeasonPayload::write, SeasonPayload::read);

	public static SeasonPayload of(SeasonView v) {
		return new SeasonPayload(v.year, v.stage, v.day, v.daysPerSeason, v.toNextStage, v.toNextSeason, (float) v.windAngle,
				(float) v.windSpeed, v.blizzard, v.dryTicks, v.total);
	}

	private void write(FriendlyByteBuf buf) {
		buf.writeDouble(year);
		buf.writeByte(stage);
		buf.writeVarInt(day);
		buf.writeVarInt(days);
		buf.writeVarLong(nextStage);
		buf.writeVarLong(nextSeason);
		buf.writeFloat(windAngle);
		buf.writeFloat(windSpeed);
		buf.writeBoolean(blizzard);
		buf.writeVarLong(dry);
		buf.writeVarLong(total);
	}

	private static SeasonPayload read(FriendlyByteBuf buf) {
		return new SeasonPayload(buf.readDouble(), Math.clamp(buf.readByte(), 0, 11), buf.readVarInt(), buf.readVarInt(), buf.readVarLong(),
				buf.readVarLong(), buf.readFloat(), buf.readFloat(), buf.readBoolean(), buf.readVarLong(),
				buf.readVarLong());
	}

	public void applyTo(SeasonView v) {
		v.year = year;
		v.stage = stage;
		v.day = day;
		v.daysPerSeason = days;
		v.toNextStage = nextStage;
		v.toNextSeason = nextSeason;
		v.windAngle = windAngle;
		v.windSpeed = windSpeed;
		v.blizzard = blizzard;
		v.dryTicks = dry;
		v.total = total;
		v.refresh();
	}

	@Override
	public Type<SeasonPayload> type() {
		return TYPE;
	}
}