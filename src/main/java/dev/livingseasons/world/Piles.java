package dev.livingseasons.world;

import dev.livingseasons.registry.ModBlocks;
import dev.livingseasons.season.Foliage;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/** Leaf piles: leaves fall onto them, the wind carries them along, feet push them aside and spring lets them rot. */
public final class Piles {
	private static final int MAX_TREE = 40;
	private static final int MAX_DROP = 6;
	/** Layers a canopy column drops per day of a 72-day year while its leaves fall. */
	private static final double FALL_PER_DAY = 0.9;
	/** In full wind an exposed pile loses a layer about this often, in ticks. */
	private static final double DRIFT_INTERVAL = 240;
	/** An average pile needs about four days to rot. */
	private static final double ROT_INTERVAL = 16000;
	/** A pile this many layers higher than the leaves beside it is a heap. */
	private static final int HEAP = 3;
	/** Leaves pushed off a path land at most this many blocks beside it. */
	private static final int FARTHEST_PUSH = 3;
	/** From this far beside the middle of a block all its leaves go to the other side. */
	private static final double BESIDE = 0.35;
	private static final int MOST_TRAILS = 8192;
	private static final int MOST_MOVES = 256;
	private static final int FORGET = 1024;
	private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos TARGET = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos BELOW = new BlockPos.MutableBlockPos();
	private static final Int2LongOpenHashMap LAST_STEP = new Int2LongOpenHashMap();
	/** Blocks that were walked free, with the game time until which no leaves settle there. */
	private static final Long2LongOpenHashMap TRAILS = new Long2LongOpenHashMap();

	private Piles() {
	}

	static void clear() {
		forgetSteps();
		TRAILS.clear();
	}

	static void forgetSteps() {
		LAST_STEP.clear();
	}

	private static boolean isTrail(ServerLevel level, BlockPos pos) {
		if (TRAILS.isEmpty()) {
			return false;
		}
		long until = TRAILS.getOrDefault(pos.asLong(), Long.MIN_VALUE);
		if (until == Long.MIN_VALUE) {
			return false;
		}
		if (level.getGameTime() < until) {
			return true;
		}
		TRAILS.remove(pos.asLong());
		return false;
	}

	/** Which pile the leaves of this tree make, or null for evergreens. */
	public static Block colourOf(BlockState leaves) {
		if (leaves.is(Tags.EVERGREEN_LEAVES) && Settings.LEAF_EVERGREEN.on()) {
			return null;
		}
		if (leaves.is(Tags.PILES_RED)) {
			return ModBlocks.LEAF_PILE_RED;
		}
		if (leaves.is(Tags.PILES_YELLOW)) {
			return ModBlocks.LEAF_PILE_YELLOW;
		}
		return leaves.is(Tags.PILES_BROWN) ? ModBlocks.LEAF_PILE_BROWN : ModBlocks.LEAF_PILE_ORANGE;
	}

	/** One visit to a column with leaves on top, for trees that keep their leaves while they shed. */
	static void fall(ServerLevel level, LevelChunk chunk, BlockState leaves, int x, int top, int z, double days, RandomSource random) {
		double gone = Foliage.fallen(SeasonView.SERVER.stages(), Foliage.altitude(top, level.getSeaLevel()));
		if (gone <= 0 || gone >= 1 || random.nextDouble() >= FALL_PER_DAY * Settings.PILE_RATE.get() * days) {
			return;
		}
		Block pile = colourOf(leaves);
		if (pile != null && ground(level, chunk, x, top, z, AT)) {
			add(level, AT, pile);
		}
	}

	/** Finds the first free spot under a tree. */
	static boolean ground(ServerLevel level, LevelChunk chunk, int x, int top, int z, BlockPos.MutableBlockPos cursor) {
		int bottom = Math.max(level.getMinY() + 1, top - MAX_TREE);
		for (int y = top; y > bottom; y--) {
			BlockState state = chunk.getBlockState(cursor.set(x, y, z));
			if (!state.isAir() && !(state.getBlock() instanceof LeavesBlock) && !state.is(Tags.SNOW_BURIES)) {
				if (ModBlocks.isPile(state)) {
					return true;
				}
				cursor.set(x, y + 1, z);
				return y < top && !(chunk.getBlockState(cursor).getBlock() instanceof LeavesBlock);
			}
		}
		return false;
	}

	/** Adds one tracked layer here. */
	public static boolean add(ServerLevel level, BlockPos pos, Block pile) {
		return add(level, pos, pile, 1);
	}

	/** Adds up to this many tracked layers here. False if there is no room for any, or somebody has just walked here. */
	static boolean add(ServerLevel level, BlockPos pos, Block pile, int amount) {
		return !isTrail(level, pos) && put(level, pos, pile, amount) > 0;
	}

	/** Adds up to this many tracked layers here and returns how many there was room for. */
	private static int put(ServerLevel level, BlockPos pos, Block pile, int amount) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
		if (chunk == null || !Settings.PILES.on()) {
			return 0;
		}
		BlockState there = chunk.getBlockState(pos);
		BlockState next;
		int highest = Settings.PILE_HEIGHT.whole();
		if (ModBlocks.isPile(there)) {
			int layers = there.getValue(LeafPileBlock.LAYERS);
			if (layers >= highest) {
				return 0;
			}
			amount = Math.min(amount, highest - layers);
			next = there.setValue(LeafPileBlock.LAYERS, layers + amount);
		} else if (there.isAir() || there.is(Tags.SNOW_BURIES)) {
			amount = Math.min(amount, highest);
			next = pile.defaultBlockState().setValue(LeafPileBlock.LAYERS, amount);
			if (!next.canSurvive(level, pos)) {
				return 0;
			}
			if (!there.isAir()) {
				Tracked.of(chunk).setOriginal(pos, there);
			}
		} else {
			return 0;
		}
		Tracked tracked = Tracked.of(chunk);
		Edits.set(level, pos, next);
		tracked.put(Tracked.PILE, pos, tracked.get(Tracked.PILE, pos) + amount);
		chunk.markUnsaved();
		return amount;
	}

	/** Takes one layer away and brings back the plant underneath when the last one goes. */
	static void take(ServerLevel level, LevelChunk chunk, BlockPos pos, BlockState state) {
		take(level, chunk, pos, state, 1);
	}

	private static void take(ServerLevel level, LevelChunk chunk, BlockPos pos, BlockState state, int amount) {
		Tracked tracked = Tracked.of(chunk);
		int layers = state.getValue(LeafPileBlock.LAYERS);
		tracked.put(Tracked.PILE, pos, tracked.get(Tracked.PILE, pos) - amount);
		if (layers > amount) {
			Edits.set(level, pos, state.setValue(LeafPileBlock.LAYERS, layers - amount));
		} else {
			BlockState original = tracked.takeOriginal(pos);
			Edits.set(level, pos, original != null && original.canSurvive(level, pos) ? original : Blocks.AIR.defaultBlockState());
		}
		chunk.markUnsaved();
	}

	/** Wind and rot for the piles of one chunk over the given number of ticks. */
	static void tick(ServerLevel level, LevelChunk chunk, Tracked tracked, RandomSource random, long ticks) {
		int count = tracked.count(Tracked.PILE);
		if (count == 0) {
			return;
		}
		SeasonView view = SeasonView.SERVER;
		boolean blows = Settings.PILE_DRIFT.on() && view.windSpeed > 0 && !(level.isRaining() && Settings.PILE_RAIN_STOPS.on());
		if (blows) {
			for (int n = Math.min(MOST_MOVES, Columns.roll(ticks * count * Settings.PILE_DRIFT_SPEED.get() / DRIFT_INTERVAL, random)); n > 0; n--) {
				int key = tracked.randomPile(random);
				if (key != Tracked.NOTHING) {
					drift(level, chunk, chunk.getPos().getBlockX(key & 15), Tracked.keyY(key), chunk.getPos().getBlockZ(key >> 4 & 15), random);
				}
			}
		}
		double stages = view.stages();
		if (stages < Settings.LEAF_TURN_FROM.get() && stages >= Settings.LEAF_REGROW_FROM.get() || !Settings.PILES.on()) {
			double speed = Settings.PILES.on() ? Settings.PILE_ROT.get() * SnowModel.yearScale() : 4;
			for (int n = Math.min(count * LeafPileBlock.MAX_LAYERS, Columns.roll(ticks * count * speed * 6 / ROT_INTERVAL, random)); n > 0; n--) {
				int key = tracked.randomPile(random);
				if (key != Tracked.NOTHING) {
					AT.set(chunk.getPos().getBlockX(key & 15), Tracked.keyY(key), chunk.getPos().getBlockZ(key >> 4 & 15));
					BlockState state = chunk.getBlockState(AT);
					if (ModBlocks.isPile(state)) {
						take(level, chunk, AT, state);
					}
				}
			}
		}
	}

	private static void drift(ServerLevel level, LevelChunk chunk, int x, int y, int z, RandomSource random) {
		if (random.nextDouble() >= WindField.speed(level, x, y, z)) {
			return;
		}
		SeasonView view = SeasonView.SERVER;
		double windX = Math.abs(view.windX());
		double windZ = Math.abs(view.windZ());
		Direction direction = random.nextDouble() * (windX + windZ) < windX ? view.windX() > 0 ? Direction.EAST : Direction.WEST
				: view.windZ() > 0 ? Direction.SOUTH : Direction.NORTH;
		AT.set(x, y, z);
		BlockState state = chunk.getBlockState(AT);
		if (ModBlocks.isPile(state)) {
			Direction lower = lower(level, chunk, AT, state.getValue(LeafPileBlock.LAYERS), random);
			move(level, chunk, AT, state, lower != null ? lower : direction);
		}
	}

	/** Wind takes the top off a heap first: the side where the leaves lie clearly lower, or null if there is none. */
	private static Direction lower(ServerLevel level, LevelChunk chunk, BlockPos pos, int layers, RandomSource random) {
		int first = random.nextInt(4);
		for (int i = 0; i < 4; i++) {
			Direction side = Direction.from2DDataValue(first + i & 3);
			TARGET.setWithOffset(pos, side);
			LevelChunk next = level.getChunkSource().getChunkNow(TARGET.getX() >> 4, TARGET.getZ() >> 4);
			if (next == null || isTrail(level, TARGET)) {
				continue;
			}
			BlockState there = next.getBlockState(TARGET);
			int height = ModBlocks.isPile(there) ? there.getValue(LeafPileBlock.LAYERS) : there.isAir() || there.is(Tags.SNOW_BURIES) ? 0 : layers;
			if (layers - height >= HEAP) {
				return side;
			}
		}
		return null;
	}

	/** Moves one tracked layer to the next block. Leaves fall over edges but do not climb walls. */
	static boolean move(ServerLevel level, LevelChunk chunk, BlockPos from, BlockState state, Direction direction) {
		TARGET.setWithOffset(from, direction);
		LevelChunk next = level.getChunkSource().getChunkNow(TARGET.getX() >> 4, TARGET.getZ() >> 4);
		if (next == null) {
			return false;
		}
		for (int drop = 0; drop <= MAX_DROP; drop++) {
			BlockState there = next.getBlockState(TARGET);
			if (!there.isAir()) {
				if (!add(level, TARGET, state.getBlock())) {
					return false;
				}
				take(level, chunk, from, state);
				return true;
			}
			if (add(level, TARGET, state.getBlock())) {
				take(level, chunk, from, state);
				return true;
			}
			TARGET.move(Direction.DOWN);
		}
		return false;
	}

	/** Somebody walks through a pile and pushes the leaves to both sides, which leaves a clear path. */
	static void walked(ServerLevel level, BlockPos pos, BlockState state, Entity entity) {
		if (!Settings.PILE_TRAIL.on()) {
			return;
		}
		Vec3 movement = entity.getKnownMovement();
		if (Math.abs(movement.x) + Math.abs(movement.z) < 0.03) {
			return;
		}
		long time = level.getGameTime();
		if (LAST_STEP.size() > FORGET) {
			LAST_STEP.clear();
		}
		long last = LAST_STEP.getOrDefault(entity.getId(), Long.MIN_VALUE / 2);
		if (time - last < Settings.PILE_TRAIL_INTERVAL.whole() && time >= last) {
			return;
		}
		LAST_STEP.put(entity.getId(), time);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), entity.getX(), entity.getY() + 0.3, entity.getZ(), 6, 0.3, 0.1, 0.3, 0.02);
		LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
		if (chunk == null) {
			return;
		}
		Direction ahead = Direction.getApproximateNearest(movement.x, 0, movement.z);
		if (ahead.getAxis().isVertical()) {
			return;
		}
		int layers = state.getValue(LeafPileBlock.LAYERS);
		int amount = Math.min(layers, Settings.PILE_TRAIL_LAYERS.whole());
		Direction right = ahead.getClockWise();
		// How far the middle of this block is to the right of whoever walks here.
		double beside = (pos.getX() + 0.5 - entity.getX()) * right.getStepX() + (pos.getZ() + 0.5 - entity.getZ()) * right.getStepZ();
		int toRight = beside > BESIDE ? amount : beside < -BESIDE ? 0 : Columns.roll(amount / 2.0, level.getRandom());
		Block pile = state.getBlock();
		if (amount == layers && Settings.PILE_TRAIL_STAYS.get() > 0) {
			if (TRAILS.size() >= MOST_TRAILS) {
				TRAILS.clear();
			}
			TRAILS.put(pos.asLong(), time + (long) (Settings.PILE_TRAIL_STAYS.get() * 20));
		}
		int left = shove(level, pos, pile, right, toRight, false);
		left = shove(level, pos, pile, right.getOpposite(), amount - toRight + left, false);
		left = shove(level, pos, pile, right, left, false);
		// Between walls, or where paths cross, the leaves have nowhere better to go.
		left = shove(level, pos, pile, ahead, left, true);
		if (left < amount) {
			take(level, chunk, pos, state, amount - left);
		}
	}

	/** Spreads leaves over the next blocks to one side and returns how many found no place. */
	private static int shove(ServerLevel level, BlockPos from, Block pile, Direction side, int amount, boolean anywhere) {
		TARGET.set(from);
		for (int block = 0; block < FARTHEST_PUSH && amount > 0; block++) {
			TARGET.move(side);
			LevelChunk next = level.getChunkSource().getChunkNow(TARGET.getX() >> 4, TARGET.getZ() >> 4);
			if (next == null) {
				break;
			}
			BlockState there = next.getBlockState(TARGET);
			if (!there.isAir() && !there.is(Tags.SNOW_BURIES) && !ModBlocks.isPile(there)) {
				break;
			}
			for (int drop = 0; drop < MAX_DROP && there.isAir() && next.getBlockState(BELOW.setWithOffset(TARGET, Direction.DOWN)).isAir(); drop++) {
				TARGET.move(Direction.DOWN);
			}
			if (anywhere || !isTrail(level, TARGET)) {
				amount -= put(level, TARGET, pile, amount);
			}
		}
		return amount;
	}
}
