package dev.livingseasons.registry;

import dev.livingseasons.LivingSeasons;
import dev.livingseasons.block.CrackingLakeIceBlock;
import dev.livingseasons.block.DryGrassBlock;
import dev.livingseasons.block.MachineBlock;
import dev.livingseasons.block.MachineBlockEntity;
import dev.livingseasons.block.PuddleBlock;
import dev.livingseasons.block.RiverSwellBlock;
import dev.livingseasons.block.RoofIcicleBlock;
import dev.livingseasons.block.ScorchedGrassBlock;
import dev.livingseasons.world.LeafPileBlock;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class ModBlocks {
	public static final Block LEAF_PILE_ORANGE = pile("orange", MapColor.COLOR_ORANGE);
	public static final Block LEAF_PILE_RED = pile("red", MapColor.COLOR_RED);
	public static final Block LEAF_PILE_YELLOW = pile("yellow", MapColor.COLOR_YELLOW);
	public static final Block LEAF_PILE_BROWN = pile("brown", MapColor.COLOR_BROWN);
	public static final List<Block> PILES = List.of(LEAF_PILE_ORANGE, LEAF_PILE_RED, LEAF_PILE_YELLOW, LEAF_PILE_BROWN);

	public static final Block THIN_ICE = register("thin_ice", p -> new CrackingLakeIceBlock(true, p), ice().strength(0.2F));
	public static final Block LAKE_ICE = register("lake_ice", p -> new CrackingLakeIceBlock(false, p), ice().strength(0.4F));
	public static final Block SCORCHED_GRASS = register("scorched_grass", ScorchedGrassBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.6F).sound(BlockSoundSets.GRAVEL).randomTicks());
	public static final Block DRY_GRASS = register("dry_grass", DryGrassBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.6F).sound(BlockSoundSets.GRASS));
	public static final Block PUDDLE = register("puddle", PuddleBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.WATER).replaceable().noCollision().noOcclusion().instabreak().noLootTable()
					.pushReaction(PushReaction.POPPED));
	public static final Block RIVER_SWELL = register("river_swell", RiverSwellBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.WATER).replaceable().noCollision().strength(100).noLootTable()
					.pushReaction(PushReaction.POPPED));
	public static final Block ROOF_ICICLE = register("roof_icicle", RoofIcicleBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.ICE).noOcclusion().noCollision().sound(BlockSoundSets.ICICLE).strength(0.3F)
					.isRedstoneConductor((state, level, pos) -> false).pushReaction(PushReaction.POPPED));
	public static final Block COOLER = register("cooler", p -> new MachineBlock(true, p), machine());
	public static final Block HEATER = register("heater", p -> new MachineBlock(false, p),
			machine().lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 9 : 0));

	public static final BlockEntityType<MachineBlockEntity> MACHINE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			LivingSeasons.id("machine"), FabricBlockEntityTypeBuilder.create(MachineBlockEntity::new, COOLER, HEATER).build());

	private ModBlocks() {
	}

	private static Block pile(String colour, MapColor map) {
		return register("leaf_pile_" + colour, LeafPileBlock::new, BlockBehaviour.Properties.of().mapColor(map).forceSolidOff().noOcclusion()
				.strength(0.1F).sound(BlockSoundSets.LEAF_LITTER).ignitedByLava().pushReaction(PushReaction.POPPED).dynamicShape());
	}

	private static BlockBehaviour.Properties ice() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.ICE).friction(0.98F).sound(BlockSoundSets.ICE).noOcclusion().noLootTable()
				.isValidSpawn((state, level, pos, type) -> false).isRedstoneConductor((state, level, pos) -> false);
	}

	private static BlockBehaviour.Properties machine() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5, 6).requiresCorrectToolForDrops().sound(BlockSoundSets.IRON);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, LivingSeasons.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	public static boolean isPile(BlockState state) {
		return state.getBlock() instanceof LeafPileBlock;
	}

	public static boolean isLakeIce(BlockState state) {
		return state.is(THIN_ICE) || state.is(LAKE_ICE) || state.is(Blocks.ICE);
	}

	/** Leaves in a pile catch fire as easily as those on a tree and burn faster. */
	public static void register() {
		// Up to 1.0 the mod had its own mud. Worlds that still hold it get the real thing.
		BuiltInRegistries.BLOCK.addAlias(LivingSeasons.id("soggy_ground"), BuiltInRegistries.BLOCK.getKey(Blocks.MUD));
		PILES.forEach(pile -> FlammableBlockRegistry.getDefaultInstance().add(pile, 60, 100));
	}
}