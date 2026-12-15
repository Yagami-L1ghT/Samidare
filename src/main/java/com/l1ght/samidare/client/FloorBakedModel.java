package com.l1ght.samidare.client;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReferenceArray;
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
    // All stairs, corners, slabs and their block states use the same three source images.
    // Owned by this reload only. Don't pin transient quads supplied by other model wrappers.
    static final class Tiles {
        final TextureAtlasSprite[] sprites;
        final net.minecraft.resources.ResourceLocation[] names;
        volatile boolean[] compatible;
        final Map<BakedQuad, AtomicReferenceArray<BakedQuad>> samples = new com.google.common.collect.MapMaker()
                .weakKeys().makeMap();

        Tiles(net.minecraft.resources.ResourceLocation[] names) {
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
        return super.getModelData(level, pos, state, data).derive()
                .with(SAMPLE, (x & 3) | (y & 3) << 2 | (z & 3) << 4 | variant << 6).build();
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
        var out = new BakedQuad[quads.size()];
        for (int i = 0; i < out.length; i++) {
            BakedQuad quad = quads.get(i);

        if (!quad.getSprite().contents().name().equals(tiles.sprites[0].contents().name())) {
                out[i] = quad;
                continue;
            }
            // Only two coordinates affect a face. Keep the original 3D hash for variant selection.
            Direction.Axis axis = quad.getDirection().getAxis();
            int u = axis == Direction.Axis.X ? z : x;
            int v = axis == Direction.Axis.Y ? z : y;
            int index = (variant << 4) | (v << 2) | u;
            var remapped = tiles.samples.computeIfAbsent(quad, ignored -> new AtomicReferenceArray<>(48));
            BakedQuad result = remapped.get(index);
            if (result == null) {
                result = remap(quad, tiles.sprites[variant], u, v);
                if (!remapped.compareAndSet(index, null, result)) result = remapped.get(index);
            }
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
        float uMin = flip ? 3f - cell : cell;
        for (int index = 0; index < 4; index++) {
            int offset = index * IQuadTransformer.STRIDE;
            float x = Float.intBitsToFloat(vertices[offset + IQuadTransformer.POSITION]);
            float y = Float.intBitsToFloat(vertices[offset + IQuadTransformer.POSITION + 1]);
            float z = Float.intBitsToFloat(vertices[offset + IQuadTransformer.POSITION + 2]);
            float u = cell + (axis == Direction.Axis.X ? z : x);
            if (flip) u = 4f - u;
            float v = axis == Direction.Axis.Y ? row + z : 4f - (row + y);
            u = net.minecraft.util.Mth.clamp(u, uMin, uMin + 1f);
            float vMin = axis == Direction.Axis.Y ? row : 3f - row;
            v = net.minecraft.util.Mth.clamp(v, vMin, vMin + 1f);
            vertices[offset + IQuadTransformer.UV0] = Float.floatToRawIntBits(sprite.getU(16f * u / 4f));
            vertices[offset + IQuadTransformer.UV0 + 1] = Float.floatToRawIntBits(sprite.getV(16f * v / 4f));
        }
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), sprite, quad.isShade(), quad.hasAmbientOcclusion());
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
