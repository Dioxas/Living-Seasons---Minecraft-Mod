package dev.livingseasons.client;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import dev.livingseasons.LivingSeasons;
import dev.livingseasons.item.FreezingBagItem;
import dev.livingseasons.season.SeasonView;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.core.Registry;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** What item models may ask about: whether a freezing bag is still frozen, and which season it is. */
final class ItemProperties {
	private record Frozen() implements ConditionalItemModelProperty {
		static final MapCodec<Frozen> CODEC = MapCodec.unit(new Frozen());

		@Override
		public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext context) {
			return FreezingBagItem.isFrozen(stack, SeasonView.CLIENT.total);
		}

		@Override
		public MapCodec<Frozen> type() {
			return CODEC;
		}
	}

	private record SeasonNumber() implements RangeSelectItemModelProperty {
		static final MapCodec<SeasonNumber> CODEC = MapCodec.unit(new SeasonNumber());

		@Override
		public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
			return SeasonView.CLIENT.currentStage().season().ordinal();
		}

		@Override
		public MapCodec<SeasonNumber> type() {
			return CODEC;
		}
	}

	private ItemProperties() {
	}

	static void register() {
		Registry.register(BuiltInClientRegistries.CONDITIONAL_ITEM_MODEL_PROPERTY_TYPE, LivingSeasons.id("frozen"), Frozen.CODEC);
		Registry.register(BuiltInClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE, LivingSeasons.id("season"), SeasonNumber.CODEC);
	}
}