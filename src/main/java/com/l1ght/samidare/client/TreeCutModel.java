package com.l1ght.samidare.client;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.client.sra.StreetDetail;
import com.l1ght.samidare.urban.UrbanParts;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import net.minecraftforge.client.model.pipeline.QuadBakingVertexConsumer;

/** Close only exposed cuts. No saved mask, tree search, per-frame work or model per pruning pattern. */
final class TreeCutModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Integer> CUTS = new ModelProperty<>();
    private record Catalog(String[] tiles, float[][] vertices, int[][] patches, Map<String,int[][]> trees) {}
    private static final Catalog CATALOG = UrbanParts.read("tree_cuts", Catalog.class);
    private final IntegerProperty part;
    private final int[][] links;
    private final Library library;

    private TreeCutModel(BakedModel base, IntegerProperty part, int[][] links, Library library) {
        super(base);
        this.part = part;
        this.links = links;
        this.library = library;
    }

    static void wrap(ModelEvent.ModifyBakingResult event) {
        var library = new Library(event);
        var models = event.getModels();
        CATALOG.trees.forEach((name, links) -> {
            var id = new ResourceLocation(Samidare.MOD_ID, name);
            var block = BuiltInRegistries.BLOCK.get(id);
            if (!(block instanceof MultiBlock) || !(block.getStateDefinition().getProperty("part") instanceof IntegerProperty part)) return;
            var shared = new IdentityHashMap<BakedModel,TreeCutModel>();
            for (var state : block.getStateDefinition().getPossibleStates()) {
                // ReflectedAssemblyModel will reflect the entire result, including the cut.
                if (MultiBlock.reflected(state)) continue;
                int i = state.getValue(part);
                if (i >= links.length || links[i].length == 0) continue;
                var key = BlockModelShaper.stateToModelLocation(id, state);
                models.computeIfPresent(key, (k,model) -> shared.computeIfAbsent(model,
                        m -> new TreeCutModel(m, part, links, library)));
            }
        });
    }

    // Export order: west, east, down, up, north, south. Reflection flips local X only.
    private static Direction side(int index, Direction front) {
        return switch (index) {
            case 0 -> front.getCounterClockWise();
            case 1 -> front.getClockWise();
            case 2 -> Direction.DOWN;
            case 3 -> Direction.UP;
            case 4 -> front;
            default -> front.getOpposite();
        };
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData incoming) {
        var base = originalModel.getModelData(level, pos, state, incoming);
        if (incoming == StreetDetail.PREVIEW) return base;
        var actual = level.getBlockState(pos);
        int index = state.getValue(part);
        var front = state.getValue(MultiBlock.FACING);
        if (!actual.is(state.getBlock()) || actual.getValue(part) != index || actual.getValue(MultiBlock.FACING) != front) return base;
        boolean flip = MultiBlock.reflected(actual);
        var row = links[index];
        int mask = 0;
        // Read just the one-block halo of the render snapshot, never a live level or the anchor.
        var cursor = new BlockPos.MutableBlockPos();
        for (int d = 0; d < row.length; d++) {
            if (row[d] == 0) continue;
            var dir = side(flip && d < 2 ? d ^ 1 : d, front);
            var neighbor = level.getBlockState(cursor.setWithOffset(pos, dir));
            if (!neighbor.is(state.getBlock()) || neighbor.getValue(part) != row[d] >>> 16
                    || neighbor.getValue(MultiBlock.FACING) != front || MultiBlock.reflected(neighbor) != flip) {
                mask |= 1 << d;
            }
        }
        return mask == 0 ? base : base.derive().with(CUTS, mask).build();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        var source = originalModel.getQuads(state, side, random, data, type);
        if (side != null || state == null || (type != null && type != RenderType.cutout())) return source;
        Integer mask = data.get(CUTS);
        if (mask == null) return source;
        var row = links[state.getValue(part)];
        var front = state.getValue(MultiBlock.FACING);
        var result = new ArrayList<>(source);
        for (int bits = mask; bits != 0; bits &= bits - 1) {
            int d = Integer.numberOfTrailingZeros(bits);
            int patch = (row[d] & 0xffff) - 1;
            for (int face : CATALOG.patches[patch]) result.add(library.face(face, front, d));
        }
        return result;
    }

    /** Shared within one atlas generation. A patch references immutable 4 x (x,y,z,u,v) records. */
    private static final class Library {
        private final Cache<Integer,BakedQuad> cache = CacheBuilder.newBuilder().maximumSize(1024).build();
        private final TextureAtlasSprite[] sprites = new TextureAtlasSprite[CATALOG.tiles.length];

        private volatile boolean resolved;
        Library(ModelEvent.ModifyBakingResult event) {}
        private synchronized void resolveSprites() {
            if (resolved) return;
            var atlas = net.minecraft.client.Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);
            for (int i = 0; i < sprites.length; i++) {
                sprites[i] = atlas.apply(new ResourceLocation(Samidare.MOD_ID, CATALOG.tiles[i]));
            }
            resolved = true;
        }

        BakedQuad face(int code, Direction front, int d) {
            int key = code << 2 | front.get2DDataValue();
            var cached = cache.getIfPresent(key);
            if (cached != null) return cached;
            if (!resolved) resolveSprites();
            var sprite = sprites[code >>> 16];
            var v = CATALOG.vertices[code & 0xffff];
            // Source tiles are square. SRA drops unused bottom rows of garden sheets
            // without moving their origin; preserve the source texel coordinates.
            float vScale = (float)sprite.contents().width() / sprite.contents().height();
            var normal = side(d, front);
            var right = front.getClockWise();
            var builder = new QuadBakingVertexConsumer.Buffered();
            builder.setSprite(sprite);
            builder.setDirection(normal);
            builder.setTintIndex(-1);
            builder.setShade(true);
            builder.setHasAmbientOcclusion(false);
            for (int i = 0; i < 20; i += 5) {
                float x = v[i]/16 - .5f, z = v[i+2]/16 - .5f;
                builder.vertex(.5f + right.getStepX()*x - front.getStepX()*z, v[i+1]/16,
                                .5f + right.getStepZ()*x - front.getStepZ()*z)
                        .color(255,255,255,255).uv(sprite.getU(16f * v[i+3]/16),sprite.getV(16f * v[i+4]/16 * vScale))
                        .uv2(0,0).normal(normal.getStepX(),normal.getStepY(),normal.getStepZ()).endVertex();
            }
            var baked = builder.getQuad();
            cache.put(key, baked);
            return baked;
        }
    }
}
