package com.l1ght.samidare.client;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.l1ght.samidare.urban.UrbanCell;
import com.l1ght.samidare.urban.UrbanBlock;
import com.l1ght.samidare.urban.UrbanParts;
import com.l1ght.samidare.urban.StreetBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.joml.Vector3f;

final class UrbanModel implements BakedModel {
    static final IGeometryLoader<Source> LOADER = (json, context) -> new Source(json.get("family").getAsString());
    private static final List<RenderType> WORLD = List.of(RenderType.solid(), RenderType.cutout(), RenderType.translucent());
    private static final List<RenderType> ITEM = List.of(Sheets.solidBlockSheet(), Sheets.cutoutBlockSheet(), Sheets.translucentItemSheet());
    private static final ModelProperty<Integer> MASONRY_PHASE = new ModelProperty<>();
    private static final ModelProperty<Integer> FASCIA_SEAMS = new ModelProperty<>();
    private static final int MASONRY_PERIOD = 4;

    private record Atlas(String resource, int width, int height, int layer) {}
    private record MeshKey(UrbanCell.Draw draw, int phase) {}
    // Each polygon is [atlas index, points]. A point contains x, y, z, u, v in model units and texels.
    private record Geometry(Atlas[] atlases, com.google.gson.JsonArray[] meshes) {}
    private static final class Assets {
        static final Geometry GEOMETRY = UrbanParts.read("geometry", Geometry.class);
        static final Geometry STREET = UrbanParts.read("street_geometry", Geometry.class);
    }

    record Source(String family) implements IUnbakedGeometry<Source> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                               ModelState state, ItemOverrides overrides, net.minecraft.resources.ResourceLocation modelLocation) {
            var geometry = com.l1ght.samidare.urban.StreetKit.blocks().containsKey(family) ? Assets.STREET : Assets.GEOMETRY;
            var pages = new TextureAtlasSprite[geometry.atlases().length];
            for (int i = 0; i < pages.length; i++) pages[i] = sprites.apply(context.getMaterial("page" + i));
            return new UrbanModel(family, pages, sprites.apply(context.getMaterial("particle")), context.getTransforms(), overrides);
        }
    }

    private record Mesh(List<BakedQuad> solid, List<BakedQuad> cutout, List<BakedQuad> transparent, List<BakedQuad> all) {
        List<BakedQuad> at(int layer) {
            return switch (layer) {
                case 0 -> solid;
                case 1 -> cutout;
                case 2 -> transparent;
                default -> all;
            };
        }
    }

    private final TextureAtlasSprite particle;
    private final TextureAtlasSprite[] sprites;
    private final ItemTransforms transforms;
    private final ItemOverrides overrides;
    private final Map<UrbanCell.Draw, Mesh> renders = new ConcurrentHashMap<>();
    private final Cache<MeshKey, Mesh> masonryRenders;
    private final List<RenderType> itemLayers;
    private final Mesh item;
    private final boolean street;
    private final boolean masonry;
    private final ChunkRenderTypeSet streetLayers;
    private final Geometry geometry;

    private UrbanModel(String family, TextureAtlasSprite[] sprites, TextureAtlasSprite particle, ItemTransforms transforms, ItemOverrides overrides) {
        this(family, sprites, particle, transforms, overrides, null);
    }

    private UrbanModel(String family, TextureAtlasSprite[] sprites, TextureAtlasSprite particle, ItemTransforms transforms,
                       ItemOverrides fallback, String heldRecipe) {
        this.sprites = sprites;
        this.particle = particle;
        this.transforms = transforms;
        var entry = com.l1ght.samidare.urban.StreetKit.blocks().get(family);
        street = entry != null;
        masonry = street && (family.startsWith("garden_wall_") || family.startsWith("yard_wall_gate_pier_"));
        masonryRenders = masonry ? CacheBuilder.newBuilder().maximumSize(768).build() : null;
        geometry = street ? Assets.STREET : Assets.GEOMETRY;
        if (street) {
            var used = new boolean[3];
            for (var form : entry.forms()) for (var cell : form.cells()) {
                for (var face : geometry.meshes()[cell.mesh()]) {
                    used[geometry.atlases()[face.getAsJsonArray().get(0).getAsInt()].layer()] = true;
                }
            }
            var layers = new ArrayList<RenderType>(3);
            for (int i = 0; i < used.length; i++) if (used[i]) layers.add(WORLD.get(i));
            streetLayers = ChunkRenderTypeSet.of(layers);
            overrides = ItemOverrides.EMPTY;
            var cells = entry.forms().stream().filter(form -> form.name().equals(entry.defaultForm())).findFirst().orElseThrow().cells();
            int[][] itemCells = cells.stream().map(c -> new int[]{c.at()[0], c.at()[1], c.at()[2], c.mesh()}).toArray(int[][]::new);
            item = item(itemCells);
            itemLayers = itemLayers(item);
            return;
        }
        streetLayers = ChunkRenderTypeSet.none();
        var spec = UrbanParts.families().get(family);
        String defaultRecipe = family + '/' + spec.defaultState();
        var source = UrbanParts.recipe(heldRecipe == null ? defaultRecipe : heldRecipe);
        overrides = heldRecipe == null ? new ItemOverrides() {
            private final Map<String, BakedModel> variants = new ConcurrentHashMap<>();

            @Override
            public BakedModel resolve(BakedModel model, ItemStack stack, ClientLevel level, LivingEntity entity, int seed) {
                String key = UrbanBlock.recipeFrom(stack);
                var part = UrbanParts.recipe(key);
                if (part == null || !family.equals(part.family()) || defaultRecipe.equals(key)) {
                    return fallback.resolve(model, stack, level, entity, seed);
                }
                return variants.computeIfAbsent(key, k -> new UrbanModel(family, sprites, particle, transforms, fallback, k));
            }
        } : ItemOverrides.EMPTY;
        item = item(source.cells());
        itemLayers = itemLayers(item);
    }

    private Mesh item(int[][] cells) {
        int loX = Integer.MAX_VALUE, loY = loX, loZ = loX;
        int hiX = Integer.MIN_VALUE, hiY = hiX, hiZ = hiX;
        for (int[] c : cells) {
            loX = Math.min(loX, c[0]); loY = Math.min(loY, c[1]); loZ = Math.min(loZ, c[2]);
            hiX = Math.max(hiX, c[0]); hiY = Math.max(hiY, c[1]); hiZ = Math.max(hiZ, c[2]);
        }
        float size = Math.max(1, Math.max(hiX - loX, Math.max(hiY - loY, hiZ - loZ)) + 1);
        float mx = (loX + hiX + 1) * .5f, my = (loY + hiY + 1) * .5f, mz = (loZ + hiZ + 1) * .5f;
        var layers = new MeshBuilder();
        for (int[] c : cells) append(layers, c[3], 0, c[0] - mx, c[1] - my, c[2] - mz, size, true, null);
        return layers.finish();
    }

    private static List<RenderType> itemLayers(Mesh item) {
        var used = new ArrayList<RenderType>(3);
        for (int i = 0; i < ITEM.size(); i++) if (!item.at(i).isEmpty()) used.add(ITEM.get(i));
        return List.copyOf(used);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData incoming) {
        if (state.getBlock() instanceof StreetBlock block && block.longFasciaCover()) {
            return incoming.derive().with(FASCIA_SEAMS, block.fasciaCoverSeams(level, pos, state)).build();
        }
        if (masonry) {
            int columnX = Math.floorMod(pos.getX(), MASONRY_PERIOD);
            int columnZ = Math.floorMod(pos.getZ(), MASONRY_PERIOD);
            int row = Math.floorMod(-pos.getY(), MASONRY_PERIOD);
            int phase = columnX + MASONRY_PERIOD * (columnZ + MASONRY_PERIOD * row);
            return incoming.derive().with(MASONRY_PHASE, phase).build();
        }
        if (state.getBlock() instanceof StreetBlock block && block.wallSkin() != null) {
            return RoofWallModel.withWindowWall(level, pos,
                    state.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING),
                    state.getValue(StreetBlock.WALL_SOURCE), incoming);
        }
        if (!(level.getBlockEntity(pos) instanceof UrbanCell cell)) return incoming;
        ModelData data = cell.getModelData();
        return cell.hasRoofBacking() ? RoofWallModel.withSupport(level, pos, data) : data;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
        if (state != null && state.getBlock() instanceof StreetBlock block) {
            if (side != null) return List.of();
            Integer phase = masonry ? data.get(MASONRY_PHASE) : null;
            var quads = bake(new UrbanCell.Draw(block.mesh(state), block.turns(state)), phase)
                    .at(layer == null ? -1 : WORLD.indexOf(layer));
            if (block.modularCanopy() || data.has(FASCIA_SEAMS)) {
                int seams = data.has(FASCIA_SEAMS) ? data.get(FASCIA_SEAMS) : 0;
                // Only cull exactly shared boundary faces; keep the top, soffit and actual end caps.
                return quads.stream().filter(quad -> !coveredCanopyFace(quad, block.modularCanopy(), seams)).toList();
            }
            String marker = block.wallSkin();
            return marker != null && RoofWallModel.hasSupport(data) && layer != RenderType.translucent()
                    ? RoofWallModel.inheritWindowWall(quads, data, marker) : quads;
        }
        if (state == null) return side == null ? item.at(layer == null ? -1 : ITEM.indexOf(layer)) : List.of();
        if (side != null && (!side.getAxis().isHorizontal() || !RoofWallModel.hasSupport(data))) return List.of();
        var pieces = data.get(UrbanCell.GEOMETRY);
        if (pieces == null || pieces.isEmpty()) return List.of();
        int index = layer == null ? -1 : WORLD.indexOf(layer);
        if (pieces.size() == 1) return RoofWallModel.inheritGeneral(bake(pieces.get(0)).at(index), data, side);
        var quads = new ArrayList<BakedQuad>();
        for (var draw : pieces) quads.addAll(bake(draw).at(index));
        return RoofWallModel.inheritGeneral(quads, data, side);
    }

    private static boolean coveredCanopyFace(BakedQuad quad, boolean roof, int seams) {
        var side = quad.getDirection();
        if (side.getAxis().isVertical() || !roof && (seams & 1 << side.get2DDataValue()) == 0) return false;
        int index = side.getAxis() == Direction.Axis.X ? 0 : 2;
        float boundary = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
        float minY = Float.POSITIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        int[] vertices = quad.getVertices();
        for (int i = 0; i < 4; i++) {
            int offset = i * IQuadTransformer.STRIDE + IQuadTransformer.POSITION;
            if (Math.abs(Float.intBitsToFloat(vertices[offset + index]) - boundary) > .0001f) return false;
            float y = Float.intBitsToFloat(vertices[offset + 1]);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }
        // Slab sides are covered either by the adjacent canopy or by its built-in painted fascia.
        return !roof || Math.abs(minY - 3f / 16) < .0001f && Math.abs(maxY - 6f / 16) < .0001f;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return getQuads(state, side, random, ModelData.EMPTY, null);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        if (street) return streetLayers;
        var components = data.get(UrbanCell.GEOMETRY);
        if (components == null || components.isEmpty()) return ChunkRenderTypeSet.none();
        var layers = new ArrayList<RenderType>(3);
        for (int i = 0; i < WORLD.size(); i++) {
            for (var draw : components) if (!bake(draw).at(i).isEmpty()) {
                layers.add(WORLD.get(i));
                break;
            }
        }
        return ChunkRenderTypeSet.of(layers);
    }

    @Override public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) { return itemLayers; }
    @Override public boolean useAmbientOcclusion() { return street; }
    @Override public boolean isGui3d() { return true; }
    @Override public boolean usesBlockLight() { return true; }
    @Override public boolean isCustomRenderer() { return false; }
    @Override public TextureAtlasSprite getParticleIcon() { return particle; }
    @Override public ItemTransforms getTransforms() { return transforms; }
    @Override public ItemOverrides getOverrides() { return overrides; }

    private Mesh bake(UrbanCell.Draw draw) {
        return renders.computeIfAbsent(draw, key -> buildMesh(key, null));
    }

    private Mesh bake(UrbanCell.Draw draw, Integer phase) {
        if (phase == null) return bake(draw);
        try {
            return masonryRenders.get(new MeshKey(draw, phase), () -> buildMesh(draw, phase));
        } catch (java.util.concurrent.ExecutionException failure) {
            throw new IllegalStateException("Could not bake masonry quads", failure);
        }
    }

    private Mesh buildMesh(UrbanCell.Draw draw, Integer phase) {
        var layer = new MeshBuilder();
        append(layer, draw.mesh(), draw.turns(), 0, 0, 0, 1, false, phase);
        return layer.finish();
    }

    private void append(MeshBuilder out, int idx, int turns, float x, float y, float z, float size, boolean item,
                        Integer masonryPhase) {
        for (var encoded : geometry.meshes()[idx]) {
            var polygon = encoded.getAsJsonArray();
            int atlas = polygon.get(0).getAsInt();
            var coordinates = polygon.get(1).getAsJsonArray();
            var vertices = new float[coordinates.size()][5];
            for (int n = 0; n < vertices.length; n++) {
                var source = coordinates.get(n).getAsJsonArray();
                float px = source.get(0).getAsFloat() / 16, pz = source.get(2).getAsFloat() / 16;
                for (int t = 0; t < (turns & 3); t++) {
                    float old = px;
                    px = pz;
                    pz = 1 - old;
                }
                float base = item ? .5f : 0;
                vertices[n][0] = base + (px + x) / size;
                vertices[n][1] = base + (source.get(1).getAsFloat() / 16 + y) / size;
                vertices[n][2] = base + (pz + z) / size;
                vertices[n][3] = source.get(3).getAsFloat();
                vertices[n][4] = source.get(4).getAsFloat();
            }
            if (masonryPhase != null && geometry.atlases()[atlas].resource().startsWith("block/street_kit/yard_masonry_")
                    && vertices[0][1] != vertices[2][1]) {
                int axis = vertices[0][0] == vertices[2][0] ? 2 : 0;
                int column = masonryPhase / (axis == 0 ? 1 : MASONRY_PERIOD) % MASONRY_PERIOD;
                int row = masonryPhase / (MASONRY_PERIOD * MASONRY_PERIOD);
                int texels = geometry.atlases()[atlas].width() / MASONRY_PERIOD;
                for (var vertex : vertices) {
                    vertex[3] = (column + vertex[axis]) * texels;
                    vertex[4] += row * texels;
                }
            }
            if (vertices.length == 4) {
                addQuad(out, atlas, vertices[0], vertices[1], vertices[2], vertices[3]);
            } else {
                for (int n = 1; n + 1 < vertices.length; n++) addQuad(out, atlas, vertices[0], vertices[n], vertices[n+1], vertices[n+1]);
            }
        }
    }

    private void addQuad(MeshBuilder out, int atlas, float[] a, float[] b, float[] c, float[] d) {
        var normal = new Vector3f(b[0]-a[0], b[1]-a[1], b[2]-a[2]).cross(c[0]-a[0], c[1]-a[1], c[2]-a[2]);
        if (normal.lengthSquared() < 1e-16f) {
            normal.set(c[0]-a[0], c[1]-a[1], c[2]-a[2]).cross(d[0]-a[0], d[1]-a[1], d[2]-a[2]);
            if (normal.lengthSquared() < 1e-16f) return;
        }
        normal.normalize();
        var page = geometry.atlases()[atlas];
        var sprite = sprites[atlas];
        var builder = new QuadBakingVertexConsumer.Buffered();
        builder.setSprite(sprite);
        builder.setDirection(Direction.getNearest(normal.x, normal.y, normal.z));
        builder.setTintIndex(-1);
        builder.setShade(true);
        builder.setHasAmbientOcclusion(street && page.layer() == 0);
        for (var v : new float[][]{a,b,c,d}) {
            builder.vertex(v[0],v[1],v[2]).color(255,255,255,255)
                    .uv(sprite.getU(v[3]/page.width()), sprite.getV(v[4]/page.height()))
                    .uv2(0,0).normal(normal.x, normal.y, normal.z).endVertex();
        }
        out.layers.get(page.layer()).add(builder.getQuad());
    }

    private static final class MeshBuilder {
        final List<List<BakedQuad>> layers = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        Mesh finish() {
            return new Mesh(List.copyOf(layers.get(0)), List.copyOf(layers.get(1)), List.copyOf(layers.get(2)),
                    layers.stream().flatMap(List::stream).toList());
        }
    }
}
