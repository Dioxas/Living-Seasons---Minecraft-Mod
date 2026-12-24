package dev.livingseasons.client.particle;

import org.joml.Quaternionf;

import dev.livingseasons.client.ClientSeason;
import dev.livingseasons.settings.Settings;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** Every particle of the mod. They all drift with the wind and share one hard cap. */
public final class SeasonParticle extends SingleQuadParticle {
	/** How a kind of particle looks and moves: size, seconds alive, fall per tick, how much the wind moves it, opacity. */
	public enum Kind {
		LEAF(0.11F, 14, 0.045, 0.09, 1),
		PETAL(0.07F, 14, 0.028, 0.11, 1),
		BREATH(0.09F, 1.6, -0.004, 0.02, 0.35F),
		BLOWING_SNOW(0.07F, 2.5, 0.01, 0.42, 0.85F),
		ASH(0.05F, 5, -0.012, 0.06, 1),
		HAZE(0.55F, 2.2, -0.02, 0.01, 0.10F),
		FOOTPRINT(0.16F, 90, 0, 0, 0.55F);

		final float size;
		final int life;
		final double fall;
		final double wind;
		final float opacity;

		Kind(float size, double seconds, double fall, double wind, float opacity) {
			this.size = size;
			this.life = (int) (seconds * 20);
			this.fall = fall;
			this.wind = wind;
			this.opacity = opacity;
		}
	}

	private static final int LYING_LEAF = 60;
	private static final int FADE = 12;
	private static int alive;

	private final Kind kind;
	private final float phase;
	/** Direction a footprint points in, in radians. */
	private final float heading;
	private int settled;

	private SeasonParticle(Kind kind, ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
		super(level, x, y, z, sprites.first());
		this.kind = kind;
		setSprite(sprites.get(random));
		setSize(0.05F, 0.05F);
		quadSize = kind.size * (kind == Kind.FOOTPRINT ? 1 : 0.8F + random.nextFloat() * 0.4F);
		lifetime = (int) (kind.life * (0.8 + random.nextDouble() * 0.4));
		phase = random.nextFloat() * Mth.TWO_PI;
		heading = (float) dx;
		hasPhysics = kind == Kind.LEAF || kind == Kind.PETAL || kind == Kind.BLOWING_SNOW;
		if (kind != Kind.FOOTPRINT) {
			xd = dx;
			yd = dy - kind.fall;
			zd = dz;
			roll = oRoll = kind == Kind.HAZE || kind == Kind.BREATH ? 0 : phase;
		}
		if (kind != Kind.LEAF && kind != Kind.PETAL && kind != Kind.ASH) {
			alpha = 0;
		}
		alive++;
	}

	public static void register(SimpleParticleType type, Kind kind) {
		ParticleProviderRegistry.getInstance().register(type, sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
				alive >= Settings.PARTICLE_CAP.whole() ? null : new SeasonParticle(kind, level, x, y, z, dx, dy, dz, sprites));
	}

	/** The particle engine drops everything when the world changes, without telling the particles. */
	static void forgetAll() {
		alive = 0;
	}

	public static int count() {
		return alive;
	}

	@Override
	public void remove() {
		if (!removed) {
			alive = Math.max(0, alive - 1);
		}
		super.remove();
	}

	@Override
	public void tick() {
		xo = x;
		yo = y;
		zo = z;
		oRoll = roll;
		if (age++ >= lifetime) {
			remove();
			return;
		}
		if (kind == Kind.FOOTPRINT) {
			// Fresh snow fills the print.
			if (level.isRaining() && age % 4 != 0) {
				age += 3;
			}
			fade(1);
			return;
		}
		if (onGround && kind != Kind.BLOWING_SNOW) {
			if (++settled > LYING_LEAF) {
				remove();
			}
			return;
		}
		double wind = kind.wind * ClientSeason.windSpeed();
		double sway = kind == Kind.LEAF || kind == Kind.PETAL ? 0.03 : kind == Kind.ASH ? 0.012 : 0;
		double swing = Math.sin(age * 0.13 + phase);
		xd += (ClientSeason.windX() * wind + swing * sway - xd) * 0.12;
		zd += (ClientSeason.windZ() * wind + Math.cos(age * 0.11 + phase) * sway - zd) * 0.12;
		yd += (-kind.fall * (1 + 0.5 * swing) - yd) * 0.12;
		if (sway > 0) {
			roll += (float) (0.05 + 0.05 * swing);
		}
		move(xd, yd, zd);
		if (kind == Kind.BREATH || kind == Kind.HAZE) {
			quadSize *= kind == Kind.BREATH ? 1.03F : 1.005F;
		}
		if (kind != Kind.LEAF && kind != Kind.PETAL && kind != Kind.ASH) {
			fade(FADE);
		}
	}

	private void fade(int in) {
		float edge = kind == Kind.FOOTPRINT ? lifetime / 3F : FADE;
		alpha = kind.opacity * Math.min(1, Math.min(age / (float) in, (lifetime - age) / edge));
		alpha = Math.max(0, alpha);
	}

	@Override
	public void extract(QuadParticleRenderState state, Camera camera, float partialTicks) {
		if (kind == Kind.FOOTPRINT) {
			extractRotatedQuad(state, camera, new Quaternionf().rotationY(-heading).rotateX(-Mth.HALF_PI), partialTicks);
		} else {
			super.extract(state, camera, partialTicks);
		}
	}

	@Override
	protected SingleQuadParticle.Layer getLayer() {
		return alpha < 1 || kind.opacity < 1 ? SingleQuadParticle.Layer.TRANSLUCENT : SingleQuadParticle.Layer.OPAQUE;
	}
}