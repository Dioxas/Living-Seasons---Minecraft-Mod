package dev.livingseasons.client.render;

import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import dev.livingseasons.LivingSeasons;
import dev.livingseasons.season.Foliage;
import dev.livingseasons.settings.Settings;
import dev.livingseasons.world.Tags;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws a block of leaves the way the season wants it: green, turned, thinned out, as bare twigs, budding or in blossom.
 * The block itself never changes.
 */
public final class LeafModel extends WrapperBlockStateModel {
	private static final Direction[] SIDES = Direction.values();
	/** Lifts a second layer off the first one, so the two never fight for the same depth. */
	private static final float LIFT = -0.002F;
	/** Whole trees blossom, so the choice is made per area of this many blocks. */
	private static final int TREE = 11;

	private static final int ORANGE = 0xF08A2A;
	private static final int RED_BROWN = 0xB5502C;
	private static final int YELLOW = 0xF4CC3C;
	private static final int GOLDEN = 0xE8B42E;
	private static final int PINK_RED = 0xF06A72;
	private static final int YOUNG_ON_COLOURED = 0xE4FFC0;

	/** The sprites shared by every kind of leaves. */
	private record Sprites(Material.Baked plain, Material.Baked sparse, Material.Baked twigs, Material.Baked buds, Material.Baked pink,
			Material.Baked white) {
		static Sprites of(ModelBaker baker) {
			return new Sprites(bake(baker, Identifier.withDefaultNamespace("block/oak_leaves")), bake(baker, LivingSeasons.id("block/leaves_sparse")),
					bake(baker, LivingSeasons.id("block/leaves_twigs")), bake(baker, LivingSeasons.id("block/leaves_buds")),
					bake(baker, LivingSeasons.id("block/leaves_blossom")), bake(baker, LivingSeasons.id("block/leaves_blossom_white")));
		}

		private static Material.Baked bake(ModelBaker baker, Identifier id) {
			return baker.materials().get(new Material(id), id::toString);
		}
	}

	private final Sprites sprites;
	private final int autumn;

	public LeafModel(BlockStateModel wrapped, BlockState state, ModelBaker baker) {
		super(wrapped);
		this.sprites = Sprites.of(baker);
		this.autumn = autumnColour(state);
	}

	/** Autumn colour of a kind of tree. */
	public static int autumnColour(BlockState state) {
		if (state.is(Blocks.DARK_OAK_LEAVES)) {
			return RED_BROWN;
		}
		if (state.is(Blocks.BIRCH_LEAVES)) {
			return YELLOW;
		}
		if (state.is(Blocks.CHERRY_LEAVES)) {
			return PINK_RED;
		}
		return state.is(Blocks.JUNGLE_LEAVES) ? GOLDEN : ORANGE;
	}

	public static boolean isEvergreen(BlockState state) {
		return Settings.LEAF_EVERGREEN.on() && state.is(Tags.EVERGREEN_LEAVES);
	}

	/** 0 to 1 for one block: neighbouring leaves turn one after the other instead of all at once. */
	static double turned(double stages, double altitude, double random) {
		return Math.clamp(Foliage.colour(stages, altitude) * 1.6 - random * 0.6, 0.0, 1.0);
	}

	@Override
	public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
		return null;
	}

	@Override
	public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
			Predicate<@Nullable Direction> cullTest) {
		if (!LeafState.active || isEvergreen(state)) {
			wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
			return;
		}
		double stages = LeafState.stages;
		double altitude = Foliage.altitude(pos.getY(), LeafState.seaLevel);
		double chance = Foliage.random(pos.getX(), pos.getY(), pos.getZ());
		Foliage.Look look = Foliage.look(stages, altitude, chance);
		if (look == Foliage.Look.TWIGS || look == Foliage.Look.BUDS) {
			cube(emitter, look == Foliage.Look.TWIGS ? sprites.twigs : sprites.buds, -1, 0, cullTest);
		} else {
			leaves(emitter, level, pos, state, random, cullTest, look, turned(stages, altitude, chance), Foliage.youth(stages, altitude));
		}
		if (state.is(Tags.BLOSSOMING_LEAVES) && look != Foliage.Look.TWIGS && Foliage.blossom(stages, altitude) > chance) {
			int blossom = blossoms(pos.getX(), pos.getZ());
			if (blossom != 0) {
				cube(emitter, blossom == 1 ? sprites.pink : sprites.white, -1, 2 * LIFT, cullTest);
			}
		}
	}

	/** Whether the tree at this place blossoms: 0 no, 1 pink, 2 white. */
	public static int blossoms(int x, int z) {
		double tree = Foliage.random(Math.floorDiv(x, TREE), 7, Math.floorDiv(z, TREE));
		double share = Settings.BLOSSOM_CHANCE.get() / 100;
		return tree >= share ? 0 : tree < share / 2 ? 1 : 2;
	}

	private void leaves(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
			Predicate<@Nullable Direction> cullTest, Foliage.Look look, double turned, double youth) {
		BlockTintSource tint = Minecraft.getInstance().getBlockColors().getTintSource(state, 0);
		int colour;
		boolean plain = false;
		if (state.is(Tags.ALWAYS_AUTUMN_LEAVES)) {
			colour = -1;
		} else if (tint != null) {
			int base = tint.colorInWorld(state, level, pos);
			// Leaves of other mods bring a tint that knows nothing about seasons.
			colour = tint instanceof LeafTint ? base : LeafTint.seasonal(base, state, pos);
		} else if (state.is(Blocks.CHERRY_LEAVES)) {
			colour = Colours.mix(turned, -1, autumn);
		} else {
			// The texture already has its colour, and no tint turns green into orange. Turned leaves borrow a grey texture.
			plain = turned > 0.5;
			colour = plain ? autumn : Colours.mix(youth * 0.6, -1, YOUNG_ON_COLOURED);
		}
		if (look == Foliage.Look.SPARSE) {
			cube(emitter, sprites.twigs, -1, 0, cullTest);
			cube(emitter, sprites.sparse, tint == null && !plain ? sparseColour(state, colour) : colour, LIFT, cullTest);
		} else if (plain) {
			cube(emitter, sprites.plain, colour, 0, cullTest);
		} else if (tint == null && colour == -1) {
			wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
		} else {
			int own = colour;
			emitter.pushTransform(quad -> {
				if (tint == null || quad.tintIndex() != -1) {
					quad.tintIndex(-1);
					quad.multiplyColor(own);
				}
				return true;
			});
			wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
			emitter.popTransform();
		}
	}

	/** The grey sparse texture needs a colour of its own on trees whose texture is already coloured. */
	private int sparseColour(BlockState state, int colour) {
		if (state.is(Blocks.CHERRY_LEAVES)) {
			return Colours.mix(colour == -1 ? 0 : 0.7, 0xFFC4DC, autumn);
		}
		if (state.is(Tags.ALWAYS_AUTUMN_LEAVES)) {
			return state.is(Tags.PILES_RED) ? 0xFFD8483A : state.is(Tags.PILES_YELLOW) ? 0xFF000000 | YELLOW : 0xFF000000 | ORANGE;
		}
		return state.is(Blocks.PALE_OAK_LEAVES) ? 0xFFC8CCC4 : 0xFF8FC24A;
	}

	private static void cube(QuadEmitter emitter, Material.Baked material, int colour, float depth, Predicate<@Nullable Direction> cullTest) {
		for (Direction side : SIDES) {
			if (cullTest.test(side)) {
				continue;
			}
			emitter.square(side, 0, 0, 1, 1, 0);
			if (depth != 0) {
				emitter.translate(side.getStepX() * -depth, side.getStepY() * -depth, side.getStepZ() * -depth);
			}
			emitter.uvUnitSquare();
			emitter.materialBake(material, MutableQuadView.BAKE_NORMALIZED);
			emitter.color(colour, colour, colour, colour);
			emitter.emit();
		}
	}
}