package dev.livingseasons.registry;

import dev.livingseasons.LivingSeasons;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Sound events of the mod. sounds.json builds them from vanilla recordings, so resource packs can replace them. */
public final class ModSounds {
	public static final SoundEvent AVALANCHE = register("avalanche");
	public static final SoundEvent ROOF_CREAK = register("roof_creak");
	public static final SoundEvent ROOF_COLLAPSE = register("roof_collapse");
	public static final SoundEvent ICE_CRACK = register("ice_crack");
	public static final SoundEvent ICE_BREAK = register("ice_break");
	public static final SoundEvent BLIZZARD = register("blizzard");
	public static final SoundEvent HEARTBEAT = register("heartbeat");

	private ModSounds() {
	}

	private static SoundEvent register(String name) {
		Identifier id = LivingSeasons.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void register() {
	}
}
