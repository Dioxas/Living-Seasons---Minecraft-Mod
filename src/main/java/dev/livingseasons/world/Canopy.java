package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.season.Foliage;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Takes the leaves off the trees in autumn and puts the very same blocks back in spring. What fell is remembered in the
 * chunk. Which leaf goes when follows from {@link Foliage}, so a chunk always ends up the same however often it is visited.
 */
public final class Canopy {
	private static final int STEPS = 128;
	/** Layers of a leaf pile that one block of leaves makes. */
	private static final double LAYERS_PER_LEAF = 5;
	/** Once winter is here, part of the leaves of a chunk nobody saw have already blown away. */
	private static final double LAYERS_AFTER_WINTER = 2;
	/** Every layer picks the thinnest of this many places. */
	private static final int TRIES = 4;
	private static final int LONGEST_VINE = 24;
	private static final int REACH = LeavesBlock.DECAY_DISTANCE - 1;
	private static final Predicate<BlockState> FOLIAGE = state -> state.getBlock() instanceof LeavesBlock || clings(state);
	private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos NEAR = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos GROUND = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos LOWER = new BlockPos.MutableBlockPos();

	private Canopy() {
	}

	private static boolean clings(BlockState state) {
		return state.is(Tags.FALLS_WITH_LEAVES);
	}

	/** Changes whenever the next leaf may fall or grow. */
	private static int signature(double stages) {
		int h = Settings.LEAF_BARE.whole() * 4 + Settings.LEAF_EVERGREEN.whole() * 2 + Settings.LEAF_PLACED.whole();
		for (int altitude = 0; altitude <= 1; altitude++) {
			h = h * 257 + (int) (Foliage.fallen(stages, altitude) * STEPS);
			h = h * 257 + (int) (stages < Settings.LEAF_TURN_FROM.get() ? Foliage.regrown(stages, altitude) * STEPS : 0);
		}
		return h == Tracked.NOTHING ? 0 : h;
	}

	/**
	 * Brings the trees of one chunk to today's state.
	 *
	 * @param limit the most blocks to change
	 * @param all also take leaves in spring that should not be there yet, for chunks that come from another date
	 * @return false if there is more to do
	 */
	static boolean pass(ServerLevel level, LevelChunk chunk, Tracked tracked, int limit, boolean all) {
		double stages = SeasonView.SERVER.stages();
		if (!all) {
			tracked.autumn = isAutumn(stages);
		}
		int signature = signature(stages);
		boolean fresh = tracked.canopy == Tracked.NOTHING;
		boolean grown = stages < Settings.LEAF_TURN_FROM.get() && Foliage.regrown(stages, 1) >= 1 || !Settings.LEAF_BARE.on();
		if (signature == tracked.canopy && !all && (tracked.bare.isEmpty() || !grown)) {
			return true;
		}
		int left = regrow(level, chunk, tracked, stages, grown, limit);
		boolean autumn = stages >= Settings.LEAF_TURN_FROM.get();
		if (left > 0 && !grown && Settings.LEAF_BARE.on() && (autumn ? Foliage.fallen(stages, 1) > 0 || Foliage.fallen(stages, 0) > 0 : all || fresh)) {
			left = fall(level, chunk, tracked, stages, autumn, left);
		}
		if (left <= 0) {
			return false;
		}
		tracked.canopy = signature;
		return true;
	}

	static boolean isAutumn(double stages) {
		return stages >= Settings.LEAF_TURN_FROM.get() && stages < 9;
	}

	/**
	 * Trees that are bare since another year lost their leaves again meanwhile. Lets those leaves land too, or such a chunk
	 * would have a clean floor beside chunks full of leaves.
	 *
	 * @param from how many of the bare places are done
	 * @return how many are done now
	 */
	static int shedAgain(ServerLevel level, LevelChunk chunk, Tracked tracked, int from, int limit) {
		double stages = SeasonView.SERVER.stages();
		int to = Math.min(tracked.bare.size(), from + limit);
		for (int i = from; i < to; i++) {
			int packed = tracked.bare.getInt(i);
			int key = Tracked.bareKey(packed);
			BlockState state = tracked.bareState(packed);
			int x = chunk.getPos().getBlockX(key & 15);
			int y = Tracked.keyY(key);
			int z = chunk.getPos().getBlockZ(key >> 4 & 15);
			if (state.getBlock() instanceof LeavesBlock && Foliage.isBare(stages, Foliage.altitude(y, level.getSeaLevel()), Foliage.random(x, y, z))) {
				shed(level, x, y, z, state, stages);
			}
		}
		return to;
	}

	private static void shed(ServerLevel level, int x, int y, int z, BlockState leaves, double stages) {
		Block pile = Piles.colourOf(leaves);
		if (pile == null) {
			return;
		}
		RandomSource random = level.getRandom();
		double layers = (stages < 9 ? LAYERS_PER_LEAF : LAYERS_AFTER_WINTER) * Settings.PILE_RATE.get();
		for (int amount = Columns.roll(layers, random); amount > 0; amount--) {
			land(level, x, y, z, pile, random);
		}
	}

	private static int fall(ServerLevel level, LevelChunk chunk, Tracked tracked, double stages, boolean autumn, int left) {
		LevelChunkSection[] sections = chunk.getSections();
		int minX = chunk.getPos().getMinBlockX();
		int minZ = chunk.getPos().getMinBlockZ();
		// From the top down, so snow and leaves on a branch are gone before the branch itself.
		for (int s = sections.length - 1; s >= 0; s--) {
			LevelChunkSection section = sections[s];
			if (section.hasOnlyAir() || !section.maybeHas(FOLIAGE)) {
				continue;
			}
			int minY = level.getSectionYFromSectionIndex(s) << 4;
			for (int y = 15; y >= 0; y--) {
				double altitude = Foliage.altitude(minY + y, level.getSeaLevel());
				if (autumn && Foliage.fallen(stages, altitude) <= 0) {
					continue;
				}
				for (int i = 0; i < 256; i++) {
					BlockState state = section.getBlockState(i & 15, y, i >> 4);
					if (!FOLIAGE.test(state)) {
						continue;
					}
					AT.set(minX + (i & 15), minY + y, minZ + (i >> 4));
					if (Foliage.isBare(stages, altitude, Foliage.random(AT.getX(), AT.getY(), AT.getZ())) && drop(level, chunk, tracked, state, stages, autumn)
							&& --left <= 0) {
						return 0;
					}
				}
			}
		}
		return left;
	}

	/** Takes the block at the cursor off the tree. */
	private static boolean drop(ServerLevel level, LevelChunk chunk, Tracked tracked, BlockState state, double stages, boolean autumn) {
		boolean leaves = state.getBlock() instanceof LeavesBlock;
		if (leaves ? !falls(state) : isHeld(level, state)) {
			return false;
		}
		int x = AT.getX();
		int y = AT.getY();
		int z = AT.getZ();
		if (leaves && !clear(level, chunk, tracked, x, y + 1, z)) {
			return false;
		}
		AT.set(x, y, z);
		boolean dying = leaves && !state.getValue(BlockStateProperties.PERSISTENT) && state.getValue(BlockStateProperties.DISTANCE) == LeavesBlock.DECAY_DISTANCE;
		if (!dying && !tracked.addBare(AT, state)) {
			return false;
		}
		Edits.set(level, AT, Blocks.AIR.defaultBlockState());
		chunk.markUnsaved();
		if (leaves && autumn) {
			shed(level, x, y, z, state, stages);
		}
		return true;
	}

	private static boolean falls(BlockState leaves) {
		return !(leaves.is(Tags.EVERGREEN_LEAVES) && Settings.LEAF_EVERGREEN.on()) && !leaves.getValue(BlockStateProperties.WATERLOGGED)
				&& !leaves.hasBlockEntity() && (Settings.LEAF_PLACED.on() || !leaves.getValue(BlockStateProperties.PERSISTENT));
	}

	/** Makes room above a leaf. Our own snow and leaves come down with it; anything else keeps the leaf in place. */
	private static boolean clear(ServerLevel level, LevelChunk chunk, Tracked tracked, int x, int y, int z) {
		BlockState above = chunk.getBlockState(NEAR.set(x, y, z));
		if (above.isAir()) {
			return true;
		}
		if (above.is(Blocks.SNOW)) {
			SnowCover.remove(level, chunk, x, z, Integer.MAX_VALUE);
			return chunk.getBlockState(NEAR.set(x, y, z)).isAir();
		}
		if (ModBlocks.isPile(above)) {
			tracked.put(Tracked.PILE, NEAR, 0);
			tracked.takeOriginal(NEAR);
			Edits.set(level, NEAR, Blocks.AIR.defaultBlockState());
			return true;
		}
		return FOLIAGE.test(above) || above.isCollisionShapeFullBlock(level, NEAR);
	}

	/** True if a vine or hanging moss holds on to something other than leaves, here or further up. */
	private static boolean isHeld(ServerLevel level, BlockState state) {
		NEAR.set(AT);
		for (int i = 0; i < LONGEST_VINE; i++) {
			if (state.getBlock() instanceof VineBlock) {
				for (Direction side : Direction.Plane.HORIZONTAL) {
					if (state.getValue(VineBlock.getPropertyForFace(side)) && holds(level, NEAR.getX() + side.getStepX(), NEAR.getY(), NEAR.getZ() + side.getStepZ())) {
						return true;
					}
				}
			}
			BlockState above = level.getBlockState(NEAR.move(Direction.UP));
			if (!clings(above)) {
				return holds(level, NEAR.getX(), NEAR.getY(), NEAR.getZ());
			}
			state = above;
		}
		return true;
	}

	private static boolean holds(ServerLevel level, int x, int y, int z) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
		if (chunk == null) {
			return true;
		}
		BlockState state = chunk.getBlockState(GROUND.set(x, y, z));
		return !state.isAir() && !(state.getBlock() instanceof LeavesBlock) && state.isCollisionShapeFullBlock(level, GROUND);
	}

	/** A leaf sails down and settles where the fewest lie, so that they cover the ground around a tree evenly. */
	private static void land(ServerLevel level, int x, int y, int z, Block pile, RandomSource random) {
		int fewest = Integer.MAX_VALUE;
		int scatter = Settings.PILE_SPREAD.whole();
		for (int i = 0; i < TRIES; i++) {
			int toX = x + random.nextInt(2 * scatter + 1) - scatter;
			int toZ = z + random.nextInt(2 * scatter + 1) - scatter;
			LevelChunk chunk = level.getChunkSource().getChunkNow(toX >> 4, toZ >> 4);
			if (chunk == null || !Piles.ground(level, chunk, toX, y, toZ, LOWER)) {
				continue;
			}
			BlockState there = chunk.getBlockState(LOWER);
			int layers = ModBlocks.isPile(there) ? there.getValue(LeafPileBlock.LAYERS) : 0;
			if (layers < fewest) {
				fewest = layers;
				GROUND.set(LOWER);
			}
		}
		if (fewest < Integer.MAX_VALUE) {
			Piles.add(level, GROUND, pile, 1);
		}
	}

	private static int regrow(ServerLevel level, LevelChunk chunk, Tracked tracked, double stages, boolean grown, int left) {
		IntArrayList bare = tracked.bare;
		for (int i = bare.size() - 1; i >= 0 && left > 0; i--) {
			int packed = bare.getInt(i);
			int key = Tracked.bareKey(packed);
			AT.set(chunk.getPos().getBlockX(key & 15), Tracked.keyY(key), chunk.getPos().getBlockZ(key >> 4 & 15));
			double altitude = Foliage.altitude(AT.getY(), level.getSeaLevel());
			BlockState state = tracked.bareState(packed);
			boolean leaves = state.getBlock() instanceof LeavesBlock;
			// Vines come last, when there is something to hold on to again.
			if (leaves ? Foliage.isBare(stages, altitude, Foliage.random(AT.getX(), AT.getY(), AT.getZ()))
					: Settings.LEAF_BARE.on() && (stages >= Settings.LEAF_TURN_FROM.get() ? Foliage.fallen(stages, altitude) > 0 : Foliage.regrown(stages, altitude) < 1)) {
				continue;
			}
			BlockState there = chunk.getBlockState(AT);
			if (there.is(Blocks.SNOW) || ModBlocks.isPile(there)) {
				// Our own snow melts sooner or later, so the leaf waits for it.
				if (!grown || tracked.has(Tracked.SNOW, AT)) {
					continue;
				}
				if (tracked.has(Tracked.PILE, AT)) {
					tracked.put(Tracked.PILE, AT, 0);
					tracked.takeOriginal(AT);
					there = Blocks.AIR.defaultBlockState();
				}
			}
			if (there.isAir() && (!leaves || state.getValue(BlockStateProperties.PERSISTENT) || hasTrunk(level, AT, state.getValue(BlockStateProperties.DISTANCE)))) {
				Edits.set(level, AT, state);
			}
			// A felled tree or a block somebody built here means that this leaf is gone for good.
			bare.set(i, bare.getInt(bare.size() - 1));
			bare.removeInt(bare.size() - 1);
			chunk.markUnsaved();
			left--;
		}
		if (bare.isEmpty()) {
			tracked.bareStates.clear();
		}
		return left;
	}

	private static boolean hasTrunk(LevelReader level, BlockPos pos, int reach) {
		for (int dy = -reach; dy <= reach; dy++) {
			for (int dx = Math.abs(dy) - reach; dx <= reach - Math.abs(dy); dx++) {
				int rest = reach - Math.abs(dy) - Math.abs(dx);
				for (int dz = -rest; dz <= rest; dz++) {
					NEAR.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
					if (!level.hasChunk(NEAR.getX() >> 4, NEAR.getZ() >> 4) || level.getBlockState(NEAR).is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/**
	 * While part of a tree is bare, the leaves that are left may have no connection to the trunk. They only decay if
	 * the trunk itself is gone.
	 */
	public static boolean keepsAlive(Level level, BlockPos pos) {
		if (level.isClientSide() || level.dimension() != Level.OVERWORLD || !(level instanceof ServerLevel server)) {
			return false;
		}
		LevelChunk chunk = server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
		Tracked tracked = chunk == null ? null : chunk.getAttached(Tracked.TYPE);
		return tracked != null && !tracked.bare.isEmpty() && hasTrunk(level, pos, REACH);
	}
}