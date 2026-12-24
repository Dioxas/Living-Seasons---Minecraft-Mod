package dev.livingseasons.registry;

import dev.livingseasons.LivingSeasons;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** Particle types. Only the client creates them, but both sides must know the same list. */
public final class ModParticles {
	public static final SimpleParticleType LEAF_ORANGE = register("leaf_orange");
	public static final SimpleParticleType LEAF_RED = register("leaf_red");
	public static final SimpleParticleType LEAF_YELLOW = register("leaf_yellow");
	public static final SimpleParticleType LEAF_BROWN = register("leaf_brown");
	public static final SimpleParticleType PETAL = register("petal");
	public static final SimpleParticleType BREATH = register("breath");
	public static final SimpleParticleType BLOWING_SNOW = register("blowing_snow");
	public static final SimpleParticleType ASH = register("ash");
	public static final SimpleParticleType HAZE = register("haze");
	public static final SimpleParticleType FOOTPRINT = register("footprint");

	private ModParticles() {
	}

	private static SimpleParticleType register(String name) {
		return Registry.register(BuiltInRegistries.PARTICLE_TYPE, LivingSeasons.id(name), FabricParticleTypes.simple());
	}

	public static void register() {
	}
}