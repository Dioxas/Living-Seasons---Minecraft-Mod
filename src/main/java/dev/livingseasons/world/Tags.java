package dev.livingseasons.world;

import dev.livingseasons.LivingSeasons;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Everything other mods and data packs can extend. */
public final class Tags {
	public static final TagKey<Block> HEAT_SOURCES = block("heat_sources");
	public static final TagKey<Block> SMALL_HEAT_SOURCES = block("small_heat_sources");
	public static final TagKey<Block> EVERGREEN_LEAVES = block("evergreen_leaves");
	public static final TagKey<Block> ALWAYS_AUTUMN_LEAVES = block("always_autumn_leaves");
	public static final TagKey<Block> BLOSSOMING_LEAVES = block("blossoming_leaves");
	public static final TagKey<Block> PILES_RED = block("drops_red_piles");
	public static final TagKey<Block> PILES_YELLOW = block("drops_yellow_piles");
	public static final TagKey<Block> PILES_BROWN = block("drops_brown_piles");
	public static final TagKey<Block> ROOF_WOOD = block("roofs/wood");
	public static final TagKey<Block> ROOF_GLASS = block("roofs/glass");
	public static final TagKey<Block> ROOF_STONE = block("roofs/stone");
	public static final TagKey<Block> ROOF_OTHER = block("roofs/other");
	public static final TagKey<Block> GREENHOUSE_ROOFS = block("greenhouse_roofs");
	public static final TagKey<Block> ROOM_SEALS = block("seals_rooms");
	public static final TagKey<Block> ROOM_LEAKS = block("leaks_rooms");
	public static final TagKey<Block> SNOW_BURIES = block("snow_buries");
	public static final TagKey<Block> SEASONAL_CROPS = block("seasonal_crops");
	public static final TagKey<Block> DRY_GRASS_FUEL = block("dries_in_summer");
	public static final TagKey<Block> SOIL = block("fertile_soil");
	public static final TagKey<Block> GETS_MUDDY = block("gets_muddy");
	public static final TagKey<Block> SPREADING_FLOWERS = block("spreading_flowers");
	public static final TagKey<Block> KEEPS_DRY = block("keeps_dry");
	public static final TagKey<Block> HOLDS_PUDDLES = block("holds_puddles");
	public static final TagKey<Block> FALLS_WITH_LEAVES = block("falls_with_leaves");
	public static final TagKey<EntityType<?>> HIBERNATES = TagKey.create(Registries.ENTITY_TYPE, LivingSeasons.id("hibernates"));

	private Tags() {
	}

	private static TagKey<Block> block(String name) {
		return TagKey.create(Registries.BLOCK, LivingSeasons.id(name));
	}

	public static boolean isSoil(BlockState state) {
		return state.is(SOIL);
	}
}