package dev.livingseasons.world;

import dev.livingseasons.block.CrackingLakeIceBlock;
import dev.livingseasons.registry.ModSounds;
import dev.livingseasons.settings.Settings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Thin ice breaks under anybody, lake ice only when several stand close together. */
public final class IceBreaking {
	private static final int LAST_CRACK = 3;

	private IceBreaking() {
	}

	public static void stepped(ServerLevel level, BlockPos pos, BlockState state, CrackingLakeIceBlock block, Entity entity) {
		if (!(entity instanceof LivingEntity) || entity.isSpectator() || !Settings.ICE_BREAKING.on()) {
			return;
		}
		int needed = (block.thin ? Settings.ICE_THIN_ENTITIES : Settings.ICE_LAKE_ENTITIES).whole();
		if (needed > 1 && !enough(level, entity, needed)) {
			return;
		}
		// Everything under the feet cracks, so nobody is left standing on a corner.
		AABB feet = entity.getBoundingBox();
		for (BlockPos under : BlockPos.betweenClosed(BlockPos.containing(feet.minX, pos.getY(), feet.minZ), BlockPos.containing(feet.maxX, pos.getY(), feet.maxZ))) {
			BlockState there = level.getBlockState(under);
			if (there.is(block) && there.getValue(CrackingLakeIceBlock.CRACKS) == 0) {
				crack(level, under.immutable(), there, 1);
			}
		}
	}

	private static boolean enough(ServerLevel level, Entity entity, int needed) {
		double radius = Settings.ICE_RADIUS.get();
		List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, entity.getBoundingBox().inflate(radius),
				other -> !other.isSpectator() && other.distanceToSqr(entity) <= radius * radius && other.onGround()
						&& other.getBlockStateOn().getBlock() instanceof CrackingLakeIceBlock);
		return near.size() >= needed;
	}

	private static void crack(ServerLevel level, BlockPos pos, BlockState state, int cracks) {
		Edits.set(level, pos, state.setValue(CrackingLakeIceBlock.CRACKS, cracks));
		int ticks = Math.max(LAST_CRACK, (int) Math.round(Settings.ICE_BREAK_TIME.get() * 20));
		// Three steps that add up to exactly the chosen time.
		level.scheduleTick(pos, state.getBlock(), ticks * cracks / LAST_CRACK - ticks * (cracks - 1) / LAST_CRACK);
		level.playSound(null, pos, ModSounds.ICE_CRACK, SoundSource.BLOCKS, 0.8F, 0.8F + cracks * 0.15F);
	}

	public static void advance(ServerLevel level, BlockPos pos, BlockState state) {
		int cracks = state.getValue(CrackingLakeIceBlock.CRACKS);
		if (cracks == 0) {
			return;
		}
		if (cracks < LAST_CRACK) {
			crack(level, pos, state, cracks + 1);
			return;
		}
		Edits.set(level, pos, Blocks.WATER.defaultBlockState());
		Tracked.of(level.getChunkAt(pos)).put(Tracked.ICE, pos, 0);
		level.playSound(null, pos, ModSounds.ICE_BREAK, SoundSource.BLOCKS, 1, 0.9F);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 20, 0.4, 0.1, 0.4, 0.05);
	}
}
