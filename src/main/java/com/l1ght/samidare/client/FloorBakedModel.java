package com.l1ght.samidare.client;

import com.l1ght.samidare.client.sra.RenderBudget;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.IQuadTransformer;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;

final class FloorBakedModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Integer> SAMPLE = new ModelProperty<>();
    private static final ModelData[] POSITIONS = IntStream.range(0, 192)
            .mapToObj(i -> ModelData.builder().with(SAMPLE, i).build()).toArray(ModelData[]::new);

    // Sparse: allocate only sampled pairs, not 48 slots on every new face. Each of the
    // 3 variants × 4 × 4 cells has an independent identity-keyed, reload-local budget.
    static final class Samples {
        private final QuadCopies[] cells = IntStream.range(0, 48)
                .mapToObj(i -> new QuadCopies(RenderBudget.FLOOR_FACES / 48)).toArray(QuadCopies[]::new);
    }

    // All stairs, corners, slabs and their block states use the same three source images.
    // Owned by this reload only. Don't pin transient quads supplied by other model wrappers.
    static final class Tiles {
        final TextureAtlasSprite[] sprites;
        final net.minecraft.resources.ResourceLocation[] names;
        volatile boolean[] compatible;
        final Samples samples;

        Tiles(net.minecraft.resources.ResourceLocation[] names, Samples samples) {
            this.samples = samples;
            this.names = names;
        this.sprites = new TextureAtlasSprite[names.length];
        }

    private synchronized void resolveSprites() {
        if (compatible != null) return;
        var atlas = net.minecraft.client.Minecraft.getInstance().getTextureAtlas(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS);
        for (int i = 0; i < names.length; ++i) sprites[i] = atlas.apply(names[i]);
        compatible = compatibleEdges(sprites);
        }
    }

    private final Tiles tiles;
    private final boolean inventory;

    FloorBakedModel(BakedModel original, Tiles tiles, boolean inventory) {
        super(original);
        this.tiles = tiles;
        this.inventory = inventory;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        long hash = (long) x * 127 + (long) y * 911 + (long) z * 312 + 555;
        hash ^= hash >>> 17;
        hash *= 0x9E3779B97F4A7C15L;
        int variant = (int) Math.floorMod(hash ^ (hash >>> 32), 3);
        int key = (x & 3) | (y & 3) << 2 | (z & 3) << 4 | variant << 6;
        var parent = super.getModelData(level, pos, state, data);
        return parent == ModelData.EMPTY ? POSITIONS[key] : parent.derive().with(SAMPLE, key).build();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
        Integer sample = data.get(SAMPLE);
        if (sample == null && state == null && !inventory) return super.getQuads(state, side, random, data, layer);
        int key = sample == null ? 0 : sample;
        var quads = super.getQuads(state, side, random, data, layer);
        if (quads.isEmpty()) return quads;
        int x = key & 3, y = (key >> 2) & 3, z = (key >> 4) & 3;
        if (tiles.compatible==null) tiles.resolveSprites();
        int variant = tiles.compatible[key >> 6] ? key >> 6 : 0;
        var out = quads.size() == 1 ? null : new BakedQuad[quads.size()];
        for (int i = 0; i < quads.size(); i++) {
            BakedQuad quad = quads.get(i);

        if (!quad.getSprite().contents().name().equals(tiles.sprites[0].contents().name())) {
                if (out == null) return quads;
                out[i] = quad;
                continue;
            }
            // Only two coordinates affect a face. Keep the original 3D hash for variant selection.
            Direction.Axis axis = quad.getDirection().getAxis();
            int u = axis == Direction.Axis.X ? z : x;
            int v = axis == Direction.Axis.Y ? z : y;
            int index = (variant << 4) | (v << 2) | u;
            var cache = tiles.samples.cells[index];
            BakedQuad result = cache.get(quad);
            var sprite = tiles.sprites[variant];
            if (result == null || result.getSprite() != sprite) {
                result = remap(quad, sprite, u, v);
                cache.put(quad, result);
            }
            if (out == null) return List.of(result);
            out[i] = result;
        }
        return List.of(out);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return getQuads(state, side, random, ModelData.EMPTY, null);
    }

    @Override
    public BakedModel applyTransform(net.minecraft.world.item.ItemDisplayContext context, com.mojang.blaze3d.vertex.PoseStack pose, boolean leftHand) {
        super.applyTransform(context, pose, leftHand);
        return this;
    }

    @Override
    public List<BakedModel> getRenderPasses(net.minecraft.world.item.ItemStack stack, boolean fabulous) {
        return List.of(this);
    }

    private static BakedQuad remap(BakedQuad quad, TextureAtlasSprite sprite, int cell, int row) {
        int[] vertices = quad.getVertices().clone();
        Direction.Axis axis = quad.getDirection().getAxis();
        boolean flip = quad.getDirection() == Direction.NORTH || quad.getDirection() == Direction.EAST;
        // Unlike a full cube the sill has a 45-degree face. Use its true run,
        // independent of which cardinal direction wins the normal tie after yaw.
        int p = IQuadTransformer.POSITION;
        int d = p + 2 * IQuadTransformer.STRIDE;
        float rise = Math.abs(Float.intBitsToFloat(vertices[d + 1]) - Float.intBitsToFloat(vertices[p + 1]));
        float dx = Math.abs(Float.intBitsToFloat(vertices[d]) - Float.intBitsToFloat(vertices[p]));
        float dz = Math.abs(Float.intBitsToFloat(vertices[d + 2]) - Float.intBitsToFloat(vertices[p + 2]));
        boolean bevel = Math.abs(rise - .25f) < 1e-5f && Math.abs(Math.min(dx, dz) - rise) < 1e-5f
                && Math.abs(Math.max(dx, dz) - 1f) < 1e-5f;
        for (int index = 0; index < 4; index++) {
            int offset = index * IQuadTransformer.STRIDE;
            float x = Float.intBitsToFloat(vertices[offset + IQuadTransformer.POSITION]);
            float y = Float.intBitsToFloat(vertices[offset + IQuadTransformer.POSITION + 1]);
            float z = Float.intBitsToFloat(vertices[offset + IQuadTransformer.POSITION + 2]);
            float u = cell + (axis == Direction.Axis.X ? z : x);
            if (flip) u = 4f - u;
            float v = axis == Direction.Axis.Y ? row + z : 4f - (row + y);
            if (bevel) {
                // The slope is always from one quarter to half a block up.
                float run = (y - .25f) * 1.41421356f;
                if (axis != Direction.Axis.Y) v = 4f - row - .25f - run;
                else if (dx < dz) u = cell + (x < .5f ? run : 1f - run);
                else v = row + (z < .5f ? run : 1f - run);
            } else {
                // Copings are split at both edges. Mirror each narrow lip instead
                // of clamping its two vertices onto the same texture coordinate.
                float uMin = flip ? 3f - cell : cell;
                float vMin = axis == Direction.Axis.Y ? row : 3f - row;
                u = fold(u, uMin);
                v = fold(v, vMin);
            }
            vertices[offset + IQuadTransformer.UV0] = Float.floatToRawIntBits(sprite.getU(16f * u / 4f));
            vertices[offset + IQuadTransformer.UV0 + 1] = Float.floatToRawIntBits(sprite.getV(16f * v / 4f));
        }
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), sprite, quad.isShade(), quad.hasAmbientOcclusion());
    }

    private static float fold(float value, float start) {
        return start + 1f - Math.abs(Math.abs(value - start) - 1f);
    }

    private static boolean[] compatibleEdges(TextureAtlasSprite[] sprites) {
        boolean[] match = {true, true, true};
        for (int variant = 1; variant < match.length; variant++) {
            var base = sprites[0].contents().getOriginalImage();
            var alternate = sprites[variant].contents().getOriginalImage();
            int width = base.getWidth(), height = base.getHeight();
            if (width != alternate.getWidth() || height != alternate.getHeight() || width % 4 != 0 || height % 4 != 0) {
                match[variant] = false;
                continue;
            }
            int tileWidth = width / 4, tileHeight = height / 4;
            for (int x = 0; x < width && match[variant]; x++) {
                for (int y = 0; y < height; y++) {
                    if (x % tileWidth >= 2 && x % tileWidth < tileWidth - 2
                            && y % tileHeight >= 2 && y % tileHeight < tileHeight - 2) continue;
                    if (base.getPixelRGBA(x, y) != alternate.getPixelRGBA(x, y)) {
                        match[variant] = false;
                        break;
                    }
                }
            }
        }
        return match;
    }
}
