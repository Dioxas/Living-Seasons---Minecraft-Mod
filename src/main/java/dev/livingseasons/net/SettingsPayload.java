package dev.livingseasons.net;

import dev.livingseasons.LivingSeasons;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.SettingValues;
import dev.livingseasons.settings.Settings;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Gameplay settings by name, so different mod versions can still talk to each other. */
public record SettingsPayload(boolean mayEdit, Map<String, Double> values) implements CustomPacketPayload {
	public static final Type<SettingsPayload> TYPE = new Type<>(LivingSeasons.id("settings"));
	public static final StreamCodec<FriendlyByteBuf, SettingsPayload> CODEC = CustomPacketPayload.codec(SettingsPayload::write, SettingsPayload::read);
	private static final int LIMIT = 2048;

	public static SettingsPayload of(SettingValues values, boolean mayEdit) {
		Map<String, Double> map = new LinkedHashMap<>();
		for (Setting setting : Settings.all()) {
			if (!setting.isClient()) {
				map.put(setting.id, values.get(setting));
			}
		}
		return new SettingsPayload(mayEdit, map);
	}

	private void write(FriendlyByteBuf buf) {
		buf.writeBoolean(mayEdit);
		buf.writeVarInt(values.size());
		values.forEach((id, value) -> {
			buf.writeUtf(id);
			buf.writeDouble(value);
		});
	}

	private static SettingsPayload read(FriendlyByteBuf buf) {
		boolean mayEdit = buf.readBoolean();
		int size = buf.readVarInt();
		if (size < 0 || size > LIMIT) {
			throw new IllegalArgumentException("Too many settings: " + size);
		}
		Map<String, Double> map = new LinkedHashMap<>();
		for (int i = 0; i < size; i++) {
			map.put(buf.readUtf(256), buf.readDouble());
		}
		return new SettingsPayload(mayEdit, map);
	}

	/** Unknown names and client settings are ignored; numbers are forced into range. */
	public void applyTo(SettingValues target) {
		values.forEach((id, value) -> {
			Setting setting = Settings.byId(id);
			if (setting != null && !setting.isClient()) {
				target.set(setting, value);
			}
		});
	}

	@Override
	public Type<SettingsPayload> type() {
		return TYPE;
	}
}