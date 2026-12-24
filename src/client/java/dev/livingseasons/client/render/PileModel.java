package dev.livingseasons.client.render;

import java.util.Arrays;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import dev.livingseasons.season.Foliage;
import dev.livingseasons.world.LeafPileBlock;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A leaf pile with a sloped surface. Every corner has the average height of the up to four piles that touch it, so two
 * neighbours always agree on the height of their shared edge and no gap can open between them.
 */
public final class PileModel extends WrapperBlockStateModel {
	/** Marks a neighbour that takes no part in the average, such as a wall. */
	private static final float SOLID = -1;
	/** Keeps the thinnest edge off the ground below. */
	private static final float LOWEST = 0.02F;

	/** Heights around one block, reused per mesh thread. */
	private static final class Work {
		final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		/** Heights of the 3x3 columns; index 4 is the block itself. */
		final float[] column = new float[9];
		/** Heights at the 3x3 points of this block's surface. */
		final float[] point = new float[9];
	}

	private static final ThreadLocal<Work> WORK = ThreadLocal.withInitial(Work::new);

	private final Material.Baked[] sprites;

	public PileModel(BlockStateModel wrapped, Identifier block, ModelBaker baker) {
		super(wrapped);
		this.sprites = new Material.Baked[] {bake(baker, block.withPrefix("block/")), bake(baker, block.withPath(p -> "block/" + p + "_2"))};
	}

	private static Material.Baked bake(ModelBaker baker, Identifier id) {
		return baker.materials().get(new Material(id), id::toString);
	}

	@Override
	public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
		return null;
	}

	@Override
	public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
			Predicate<@Nullable Direction> cullTest) {
		Work work = WORK.get();
		float[] column = work.column;
		float[] point = work.point;
		for (int i = 0; i < 9; i++) {
			column[i] = height(level, work.at, pos.getX() + i % 3 - 1, pos.getY(), pos.getZ() + i / 3 - 1);
		}
		// Under another pile this block is simply full; the slope belongs to the one on top.
		boolean covered = column[4] >= 1 && level.getBlockState(work.at.setWithOffset(pos, 0, 1, 0)).getBlock() instanceof LeafPileBlock;
		surface(column, point, covered);
		Material.Baked sprite = sprites[Foliage.random(pos.getX(), pos.getY(), pos.getZ()) < 0.5 ? 0 : 1];
		if (!covered) {
			top(emitter, sprite, point, 0, 0);
			top(emitter, sprite, point, 1, 0);
			top(emitter, sprite, point, 0, 1);
			top(emitter, sprite, point, 1, 1);
		}
		side(emitter, sprite, Direction.NORTH, column[1], covered, point[2], point[1], point[0]);
		side(emitter, sprite, Direction.SOUTH, column[7], covered, point[6], point[7], point[8]);
		side(emitter, sprite, Direction.WEST, column[3], covered, point[0], point[3], point[6]);
		side(emitter, sprite, Direction.EAST, column[5], covered, point[8], point[5], point[2]);
	}

	/** Height of the leaves in a column between 0 and 1, or SOLID if something else fills it. */
	private static float height(BlockAndTintGetter level, BlockPos.MutableBlockPos at, int x, int y, int z) {
		BlockState state = level.getBlockState(at.set(x, y, z));
		if (state.getBlock() instanceof LeafPileBlock) {
			return state.getValue(LeafPileBlock.LAYERS) / (float) LeafPileBlock.MAX_LAYERS;
		}
		return state.isSolidRender() ? SOLID : 0;
	}

	/** Fills in the heights at the corners, the middles of the edges and the centre. */
	static void surface(float[] column, float[] point, boolean covered) {
		if (covered) {
			Arrays.fill(point, 1);
			return;
		}
		float own = column[4];
		float corners = 0;
		for (int cz = 0; cz < 2; cz++) {
			for (int cx = 0; cx < 2; cx++) {
				float sum = 0;
				int count = 0;
				for (int dz = 0; dz < 2; dz++) {
					for (int dx = 0; dx < 2; dx++) {
						float h = column[(cz + dz) * 3 + cx + dx];
						if (h != SOLID) {
							sum += h;
							count++;
						}
					}
				}
				float corner = Math.max(LOWEST, sum / count);
				point[cz * 6 + cx * 2] = corner;
				corners += corner;
			}
		}
		for (int i = 1; i < 9; i += 2) {
			point[i] = Math.max(LOWEST, column[i] == SOLID ? own : (own + column[i]) / 2);
		}
		point[4] = Math.max(LOWEST, (own + corners / 4) / 2);
	}

	/** One quarter of the surface. */
	private static void top(QuadEmitter emitter, Material.Baked sprite, float[] point, int qx, int qz) {
		int first = qz * 3 + qx;
		float x0 = qx / 2F;
		float z0 = qz / 2F;
		float x1 = x0 + 0.5F;
		float z1 = z0 + 0.5F;
		float a = point[first];
		float b = point[first + 3];
		float c = point[first + 4];
		float d = point[first + 1];
		// The split runs through the centre of the block, so the four quarters look the same from every side.
		boolean turn = qx != qz;
		int s = turn ? 1 : 0;
		vertex(emitter, 3 & -s, x0, a, z0);
		vertex(emitter, 1 - s, x0, b, z1);
		vertex(emitter, 2 - s, x1, c, z1);
		vertex(emitter, 3 - s, x1, d, z0);
		emitter.nominalFace(Direction.UP);
		emitter.cullFace(null);
		emitter.materialBake(sprite, MutableQuadView.BAKE_NORMALIZED);
		// Slopes away from the light are a little darker, like the side faces of any other block.
		float alongX = c + d - a - b;
		float alongZ = b + c - a - d;
		int shade = Colours.grey(1 - Math.min(0.4, Math.abs(alongX) * 0.4 + Math.abs(alongZ) * 0.2) + Math.min(0, -Math.max(0, alongX + alongZ) * 0.05));
		emitter.color(shade, shade, shade, shade);
		emitter.emit();
	}

	private static void vertex(QuadEmitter emitter, int index, float x, float y, float z) {
		emitter.pos(index, x, y, z).uv(index, x, z);
	}

	/** Closes the pile towards air or a lower block, following the bent upper edge. Heights go from left to right. */
	private static void side(QuadEmitter emitter, Material.Baked sprite, Direction side, float neighbour, boolean covered, float left,
			float middle, float right) {
		if (neighbour == SOLID || neighbour > 0 && !covered) {
			return;
		}
		half(emitter, sprite, side, 0, left, middle);
		half(emitter, sprite, side, 0.5F, middle, right);
	}

	private static void half(QuadEmitter emitter, Material.Baked sprite, Direction side, float from, float left, float right) {
		emitter.square(side, from, 0, from + 0.5F, 1, 0);
		// square() starts at the upper left corner and goes round against the clock.
		emitter.pos(0, emitter.x(0), left, emitter.z(0));
		emitter.pos(3, emitter.x(3), right, emitter.z(3));
		emitter.uv(0, from, 1 - left).uv(1, from, 1).uv(2, from + 0.5F, 1).uv(3, from + 0.5F, 1 - right);
		emitter.cullFace(null);
		emitter.materialBake(sprite, MutableQuadView.BAKE_NORMALIZED);
		emitter.color(-1, -1, -1, -1);
		emitter.emit();
	}

	/** The name of a pile's block, or null for other blocks. */
	public static @Nullable Identifier nameOf(BlockState state) {
		return state.getBlock() instanceof LeafPileBlock ? BuiltInRegistries.BLOCK.getKey(state.getBlock()) : null;
	}
}
