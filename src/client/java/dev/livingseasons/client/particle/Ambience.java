package dev.livingseasons.client.particle;

import dev.livingseasons.block.ScorchedGrassBlock;
import dev.livingseasons.body.Body;
import dev.livingseasons.client.ClientSeason;
import dev.livingseasons.client.render.LeafModel;
import dev.livingseasons.client.render.LeafState;
import dev.livingseasons.registry.ModParticles;
import dev.livingseasons.season.Climate;
import dev.livingseasons.season.Curves;
import dev.livingseasons.season.Foliage;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import dev.livingseasons.world.Tags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Decides once per tick which particles appear around the player, by looking at a few random places. */
public final class Ambience {
	/** Random places per tick at the normal particle amount. */
	private static final int LEAF_TRIES = 60;
	private static final int GROUND_TRIES = 14;
	private static final int REACH = 22;
	private static final int BREATH_INTERVAL = 70;
	private static final double STEP = 0.75;
	/** Next to a fire or a bright lamp the air is too warm for clouds of breath. */
	private static final int WARM_LIGHT = 11;

	private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
	private static final RandomSource RANDOM = RandomSource.create();
	private static Vec3 lastStep = Vec3.ZERO;
	private static boolean leftFoot;

	private Ambience() {
	}

	public static void register() {
		SeasonParticle.register(ModParticles.LEAF_ORANGE, SeasonParticle.Kind.LEAF);
		SeasonParticle.register(ModParticles.LEAF_RED, SeasonParticle.Kind.LEAF);
		SeasonParticle.register(ModParticles.LEAF_YELLOW, SeasonParticle.Kind.LEAF);
		SeasonParticle.register(ModParticles.LEAF_BROWN, SeasonParticle.Kind.LEAF);
		SeasonParticle.register(ModParticles.PETAL, SeasonParticle.Kind.PETAL);
		SeasonParticle.register(ModParticles.BREATH, SeasonParticle.Kind.BREATH);
		SeasonParticle.register(ModParticles.BLOWING_SNOW, SeasonParticle.Kind.BLOWING_SNOW);
		SeasonParticle.register(ModParticles.ASH, SeasonParticle.Kind.ASH);
		SeasonParticle.register(ModParticles.HAZE, SeasonParticle.Kind.HAZE);
		SeasonParticle.register(ModParticles.FOOTPRINT, SeasonParticle.Kind.FOOTPRINT);
	}

	public static void changeLevel() {
		SeasonParticle.forgetAll();
	}

	/** True if this block of leaves is bare or already dropping coloured leaves. */
	public static boolean replacesVanillaLeaves(BlockState state, BlockPos pos) {
		if (!LeafState.active || LeafModel.isEvergreen(state)) {
			return false;
		}
		double altitude = Foliage.altitude(pos.getY(), LeafState.seaLevel);
		Foliage.Look look = Foliage.look(LeafState.stages, altitude, Foliage.random(pos.getX(), pos.getY(), pos.getZ()));
		return look == Foliage.Look.TWIGS || look == Foliage.Look.BUDS || Foliage.fallen(LeafState.stages, altitude) > 0;
	}

	public static void tick(Minecraft client, ClientLevel level) {
		if (!LeafState.active) {
			return;
		}
		double amount = Settings.PARTICLE_AMOUNT.get() / 100 * share(client.options.particles().get());
		if (amount <= 0) {
			return;
		}
		SeasonView view = SeasonView.CLIENT;
		double stages = view.stages();
		BlockPos centre = client.player.blockPosition();
		for (int i = tries(LEAF_TRIES * amount); i > 0; i--) {
			AT.set(centre.getX() + spread(), centre.getY() + RANDOM.nextInt(28) - 8, centre.getZ() + spread());
			tree(level, stages);
		}
		for (int i = tries(GROUND_TRIES * amount); i > 0; i--) {
			int x = centre.getX() + spread();
			int z = centre.getZ() + spread();
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
			if (Math.abs(y - centre.getY()) < REACH) {
				ground(level, view, AT.set(x, y, z));
			}
		}
		if (Settings.BREATH.on()) {
			breath(level, view);
		}
		footprints(level, client.player);
	}

	private static double share(ParticleStatus status) {
		return switch (status) {
			case ALL -> 1;
			case DECREASED -> 0.4;
			case MINIMAL -> 0;
		};
	}

	/** Turns a fractional number of tries into a whole one that is right on average. */
	private static int tries(double wanted) {
		return (int) (wanted + RANDOM.nextDouble());
	}

	private static int spread() {
		return RANDOM.nextInt(REACH * 2 + 1) - REACH;
	}

	/** Falling leaves and petals. */
	private static void tree(ClientLevel level, double stages) {
		BlockState state = level.getBlockState(AT);
		if (!(state.getBlock() instanceof LeavesBlock) || LeafModel.isEvergreen(state)) {
			return;
		}
		double altitude = Foliage.altitude(AT.getY(), LeafState.seaLevel);
		double fallen = Foliage.fallen(stages, altitude);
		double wind = 0.4 + ClientSeason.windSpeed();
		int x = AT.getX();
		int y = AT.getY();
		int z = AT.getZ();
		boolean open = level.getBlockState(AT.setY(y - 1)).isAir();
		AT.setY(y);
		if (!open) {
			return;
		}
		if (Settings.LEAF_FALLING.on() && Settings.LEAF_COLOUR.on() && fallen > 0 && fallen < 1 && RANDOM.nextDouble() < 0.5 * wind) {
			SimpleParticleType type = state.is(Tags.PILES_BROWN) ? ModParticles.LEAF_BROWN : state.is(Tags.PILES_RED) ? ModParticles.LEAF_RED
					: state.is(Tags.PILES_YELLOW) ? ModParticles.LEAF_YELLOW : ModParticles.LEAF_ORANGE;
			below(level, type, x, y, z);
		}
		double blossom = Foliage.blossom(stages, altitude);
		// Petals come loose while the blossom fades, not while it opens.
		if (Settings.PETALS.on() && blossom > 0 && blossom < 1 && stages > 2 && state.is(Tags.BLOSSOMING_LEAVES)
				&& LeafModel.blossoms(x, z) != 0 && RANDOM.nextDouble() < 0.6 * wind) {
			below(level, ModParticles.PETAL, x, y, z);
		}
	}

	private static void below(ClientLevel level, SimpleParticleType type, int x, int y, int z) {
		level.addParticle(type, x + RANDOM.nextDouble(), y - 0.08, z + RANDOM.nextDouble(), 0, 0, 0);
	}

	/** Blowing snow, heat haze, ash and fireflies above the surface at the given place. */
	private static void ground(ClientLevel level, SeasonView view, BlockPos.MutableBlockPos at) {
		int y = at.getY();
		BlockState surface = level.getBlockState(at);
		BlockState below = level.getBlockState(at.setY(y - 1));
		at.setY(y);
		double x = at.getX() + RANDOM.nextDouble();
		double z = at.getZ() + RANDOM.nextDouble();
		boolean snow = surface.is(Blocks.SNOW) || below.is(Blocks.SNOW) || below.is(Blocks.SNOW_BLOCK);
		if (snow && Settings.BLOWING_SNOW.on()) {
			double wind = ClientSeason.windSpeed();
			if (RANDOM.nextDouble() < Curves.ramp(wind, 0.6, 1.4) + ClientSeason.blizzard()) {
				double height = surface.is(Blocks.SNOW) ? surface.getValue(SnowLayerBlock.LAYERS) / 8.0 : 0;
				double lift = RANDOM.nextDouble() * (0.6 + 4 * ClientSeason.blizzard());
				level.addParticle(ModParticles.BLOWING_SNOW, x, y + height + 0.1 + lift, z, 0, 0.02, 0);
			}
			return;
		}
		if (below.getBlock() instanceof ScorchedGrassBlock && RANDOM.nextInt(5) == 0) {
			level.addParticle(ModParticles.ASH, x, y + 0.1, z, 0, 0.02, 0);
			return;
		}
		if (Settings.HEAT_HAZE.on() && !level.isRaining() && Body.sunlight(level) > 0.8
				&& (below.is(BlockTags.SAND) || below.is(BlockTags.BASE_STONE_OVERWORLD) || below.is(BlockTags.TERRACOTTA))) {
			Holder<Biome> biome = level.getBiome(at);
			double hot = Climate.airTemperature(view.year, biome, y, level.getSeaLevel()) - Settings.BODY_COMFORT_HIGH.get();
			if (hot > 0 && RANDOM.nextDouble() < hot / 20) {
				level.addParticle(ModParticles.HAZE, x, y + 0.4, z, 0, 0.01, 0);
			}
			return;
		}
		if (Settings.FIREFLIES.on() && !level.isRaining() && Body.sunlight(level) <= 0) {
			double season = Curves.window(view.year, 2.4, 3.5, 5.5, 6.4);
			if (RANDOM.nextDouble() < season * 0.25 && nearWater(level, at)) {
				level.addParticle(ParticleTypes.FIREFLY, x, y + 0.5 + RANDOM.nextDouble() * 2.5, z, 0, 0, 0);
			}
		}
	}

	private static boolean nearWater(ClientLevel level, BlockPos.MutableBlockPos at) {
		int x = at.getX();
		int y = at.getY();
		int z = at.getZ();
		boolean found = false;
		for (int i = 0; i < 6 && !found; i++) {
			found = level.getFluidState(at.set(x + RANDOM.nextInt(13) - 6, y - 1 - RANDOM.nextInt(2), z + RANDOM.nextInt(13) - 6)).is(FluidTags.WATER);
		}
		at.set(x, y, z);
		return found;
	}

	/** Small clouds in front of every player's mouth while the air is cold. */
	private static void breath(ClientLevel level, SeasonView view) {
		for (AbstractClientPlayer player : level.players()) {
			if ((player.tickCount + player.getId() * 7) % BREATH_INTERVAL > 5 || player.isSpectator() || player.isUnderWater() || player.isInvisible()) {
				continue;
			}
			BlockPos eyes = BlockPos.containing(player.getEyePosition());
			double air = Climate.airTemperature(view.year, level.getBiome(eyes), eyes.getY(), level.getSeaLevel())
					- Settings.NIGHT_DROP.get() * (1 - Body.sunlight(level));
			if (air > Settings.BODY_COMFORT_LOW.get() || level.getBrightness(LightLayer.BLOCK, eyes) > WARM_LIGHT) {
				continue;
			}
			Vec3 look = player.getLookAngle();
			Vec3 mouth = player.getEyePosition().add(look.scale(0.35)).subtract(0, 0.18, 0);
			level.addParticle(ModParticles.BREATH, mouth.x, mouth.y, mouth.z, look.x * 0.05 + player.getDeltaMovement().x, look.y * 0.05,
					look.z * 0.05 + player.getDeltaMovement().z);
		}
	}

	private static void footprints(ClientLevel level, AbstractClientPlayer player) {
		if (!Settings.SNOW_FOOTPRINTS.on() || !player.onGround() || player.isSpectator()) {
			return;
		}
		Vec3 now = player.position();
		double dx = now.x - lastStep.x;
		double dz = now.z - lastStep.z;
		double moved = dx * dx + dz * dz;
		if (moved < STEP * STEP) {
			return;
		}
		lastStep = now;
		if (moved > 16) {
			return;
		}
		AT.set(player.blockPosition());
		BlockState state = level.getBlockState(AT);
		double top;
		if (state.is(Blocks.SNOW)) {
			top = AT.getY() + state.getValue(SnowLayerBlock.LAYERS) / 8.0;
		} else {
			state = level.getBlockState(AT.setY(AT.getY() - 1));
			if (!state.is(Blocks.SNOW) && !state.is(Blocks.SNOW_BLOCK)) {
				return;
			}
			top = AT.getY() + (state.is(Blocks.SNOW) ? state.getValue(SnowLayerBlock.LAYERS) / 8.0 : 1);
		}
		leftFoot = !leftFoot;
		double length = Math.sqrt(moved);
		double side = leftFoot ? 0.13 : -0.13;
		level.addParticle(ModParticles.FOOTPRINT, now.x - dz / length * side, top + 0.012, now.z + dx / length * side, Math.atan2(-dx, dz) + Math.PI, 0, 0);
	}
}