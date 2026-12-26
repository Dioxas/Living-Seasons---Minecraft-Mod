package dev.livingseasons.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.livingseasons.LivingSeasons;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Everything the mod itself placed in one chunk. Only these amounts may melt, thaw, slide or disappear, so snow, ice
 * and water from players or world generation are never touched.
 */
public final class Tracked {
	/** Snow layers in a snow block. */
	public static final int SNOW = 0;
	/** Leaf layers in a leaf pile. */
	public static final int PILE = 1;
	/** Frozen water; the value is the distance from the shore. */
	public static final int ICE = 2;
	/** Water sources made from meltwater. */
	public static final int WATER = 3;
	/** Fertile ground after a fire; the value is the calendar hour (1,000 ticks) when it ends. */
	public static final int SOIL = 4;
	/** Crops planted in spring. */
	public static final int SPRING_CROP = 5;
	/** Meltwater layers waiting at a drain spot. */
	public static final int DRAIN = 6;
	/** Our leaf layers under snow. */
	public static final int BURIED_PILE = 7;
	/** Flowers that spread in spring and wither at the end of summer. */
	public static final int FLOWER = 8;
	/** Shallow puddles of meltwater. */
	public static final int PUDDLE = 9;
	private static final int KINDS = 10;
	private static final int KEY_BITS = 20;
	private static final int KEY_MASK = (1 << KEY_BITS) - 1;
	private static final int MOST_STATES = 1 << 32 - KEY_BITS - 1;
	public static final int NOTHING = Integer.MIN_VALUE;

	private record Original(int key, BlockState state) {
		static final Codec<Original> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("pos").forGetter(Original::key),
				BlockState.CODEC.fieldOf("state").forGetter(Original::state)).apply(i, Original::new));
	}

	public static final Codec<Tracked> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.optionalFieldOf("seen", -1L).forGetter(t -> t.seen),
			Codec.INT_STREAM.listOf().fieldOf("kinds").forGetter(Tracked::packKinds),
			Original.CODEC.listOf().optionalFieldOf("originals", List.of()).forGetter(Tracked::packOriginals),
			Codec.INT_STREAM.optionalFieldOf("bare").forGetter(t -> t.bare.isEmpty() ? Optional.empty() : Optional.of(IntStream.of(t.bare.toIntArray()))),
			BlockState.CODEC.listOf().optionalFieldOf("bare_states", List.of()).forGetter(t -> List.copyOf(t.bareStates)),
			Codec.INT.optionalFieldOf("canopy", NOTHING).forGetter(t -> t.canopy),
			Codec.BOOL.optionalFieldOf("jumped", false).forGetter(t -> t.jumped),
			Codec.BOOL.optionalFieldOf("autumn", false).forGetter(t -> t.autumn)
	).apply(i, Tracked::new));

	public static final AttachmentType<Tracked> TYPE = AttachmentRegistry.<Tracked>builder().persistent(CODEC).initializer(Tracked::new)
			.buildAndRegister(LivingSeasons.id("tracked"));

	/** Makes the type known before the first chunk is read. Data of a type that is unknown then would be lost. */
	public static void register() {
	}

	private final Int2IntOpenHashMap[] kinds = new Int2IntOpenHashMap[KINDS];
	/** The block that stood where the mod put mud, scorched grass or snow over a plant. */
	private final Int2ObjectOpenHashMap<BlockState> originals = new Int2ObjectOpenHashMap<>();
	/** Keys of all piles in a list, so that one can be picked at random. May hold stale entries. */
	private final IntArrayList pileList = new IntArrayList();
	/** Calendar total when this chunk was last simulated, or -1 for never. */
	public long seen = -1;
	/** Calendar total when the chunk was last marked for saving. */
	long saved = -1;
	/** The date was changed by hand since this chunk was last simulated. */
	boolean jumped;
	/** The chunk was last looked at in autumn, so its piles are the leaves of that autumn. */
	boolean autumn;
	/** What the season wanted from the trees when they were last looked at. */
	int canopy = NOTHING;
	/** Leaves that fell and will grow back: the place in the low bits, the number of the block state above. */
	final IntArrayList bare = new IntArrayList();
	final List<BlockState> bareStates = new ArrayList<>();

	public Tracked() {
		for (int i = 0; i < KINDS; i++) {
			kinds[i] = new Int2IntOpenHashMap(0);
		}
	}

	private Tracked(long seen, List<IntStream> packed, List<Original> originals, Optional<IntStream> bare, List<BlockState> bareStates, int canopy,
			boolean jumped, boolean autumn) {
		this();
		this.seen = seen;
		this.saved = seen;
		this.canopy = canopy;
		this.jumped = jumped;
		this.autumn = autumn;
		this.bareStates.addAll(bareStates);
		bare.ifPresent(stream -> stream.filter(packedLeaf -> packedLeaf >>> KEY_BITS < bareStates.size()).forEach(this.bare::add));
		for (int kind = 0; kind < Math.min(KINDS, packed.size()); kind++) {
			int[] data = packed.get(kind).toArray();
			for (int i = 0; i + 1 < data.length; i += 2) {
				kinds[kind].put(data[i], data[i + 1]);
			}
		}
		pileList.addAll(kinds[PILE].keySet());
		originals.forEach(o -> this.originals.put(o.key, o.state));
	}

	private List<IntStream> packKinds() {
		List<IntStream> result = new ArrayList<>(KINDS);
		for (Int2IntOpenHashMap map : kinds) {
			int[] data = new int[map.size() * 2];
			int at = 0;
			for (Int2IntMap.Entry entry : map.int2IntEntrySet()) {
				data[at++] = entry.getIntKey();
				data[at++] = entry.getIntValue();
			}
			result.add(IntStream.of(data));
		}
		return result;
	}

	private List<Original> packOriginals() {
		List<Original> result = new ArrayList<>(originals.size());
		for (Int2ObjectMap.Entry<BlockState> entry : originals.int2ObjectEntrySet()) {
			result.add(new Original(entry.getIntKey(), entry.getValue()));
		}
		return result;
	}

	public static Tracked of(LevelChunk chunk) {
		return chunk.getAttachedOrCreate(TYPE);
	}

	/** Column in the low byte, height above. Heights are offset so the key is never negative. */
	public static int key(int x, int y, int z) {
		return (y + 2048) << 8 | (z & 15) << 4 | x & 15;
	}

	public static int key(BlockPos pos) {
		return key(pos.getX(), pos.getY(), pos.getZ());
	}

	public static int keyY(int key) {
		return (key >> 8) - 2048;
	}

	public int get(int kind, BlockPos pos) {
		return kinds[kind].get(key(pos));
	}

	public boolean has(int kind, BlockPos pos) {
		return kinds[kind].containsKey(key(pos));
	}

	/** Stores a value; zero or less removes the entry. */
	public void put(int kind, BlockPos pos, int value) {
		if (value <= 0) {
			kinds[kind].remove(key(pos));
		} else if (kinds[kind].put(key(pos), value) == 0 && kind == PILE) {
			pileList.add(key(pos));
		}
	}

	/** A random pile, or {@link #NOTHING} if the pick was no longer there. */
	public int randomPile(RandomSource random) {
		if (pileList.isEmpty()) {
			return NOTHING;
		}
		int at = random.nextInt(pileList.size());
		int key = pileList.getInt(at);
		if (kinds[PILE].containsKey(key)) {
			return key;
		}
		int last = pileList.removeInt(pileList.size() - 1);
		if (at < pileList.size()) {
			pileList.set(at, last);
		}
		return NOTHING;
	}

	public Int2IntOpenHashMap map(int kind) {
		return kinds[kind];
	}

	public BlockState original(BlockPos pos) {
		return originals.get(key(pos));
	}

	public void setOriginal(BlockPos pos, BlockState state) {
		originals.put(key(pos), state);
	}

	public BlockState takeOriginal(BlockPos pos) {
		return originals.remove(key(pos));
	}

	public Int2ObjectOpenHashMap<BlockState> originals() {
		return originals;
	}

	/** Remembers a leaf that fell. False if this chunk holds too many different ones. */
	boolean addBare(BlockPos pos, BlockState state) {
		int number = bareStates.indexOf(state);
		if (number < 0) {
			if (bareStates.size() >= MOST_STATES) {
				return false;
			}
			number = bareStates.size();
			bareStates.add(state);
		}
		bare.add(number << KEY_BITS | key(pos));
		return true;
	}

	static int bareKey(int packed) {
		return packed & KEY_MASK;
	}

	BlockState bareState(int packed) {
		return bareStates.get(packed >>> KEY_BITS);
	}

	public int bareLeaves() {
		return bare.size();
	}

	public int count(int kind) {
		return kinds[kind].size();
	}
}