package com.l1ght.samidare.client;

import com.l1ght.samidare.client.sra.SectionLod;
import com.l1ght.samidare.client.sra.RenderBudget;
import com.l1ght.samidare.client.sra.StreetDetail;
import com.l1ght.samidare.client.sra.StreetDetail.Tier;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.l1ght.samidare.urban.UrbanCell;
import com.l1ght.samidare.urban.UrbanBlock;
import com.l1ght.samidare.urban.UrbanParts;
import com.l1ght.samidare.urban.StreetBlock;
import com.l1ght.samidare.urban.StreetKit;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import com.l1ght.samidare.client.model.ItemOverrides;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import com.l1ght.samidare.client.model.SceneModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import com.l1ght.samidare.client.model.SceneLayers;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import com.l1ght.samidare.client.model.SceneDecorator;
import com.l1ght.samidare.client.model.Quad261;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.joml.Vector3f;

final class UrbanModel implements SceneModel {
    static final net.neoforged.neoforge.client.model.UnbakedModelLoader<com.l1ght.samidare.client.model.SceneSource> LOADER = com.l1ght.samidare.client.model.SceneSource.loader((json, context) -> new Source(json.get("family").getAsString()));
    private static final List<RenderType> WORLD = List.of(net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock(), net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock(), net.minecraft.client.renderer.rendertype.RenderTypes.translucentMovingBlock());
    private static final List<RenderType> PAINT = List.of(net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock(), net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock(), net.minecraft.client.renderer.rendertype.RenderTypes.translucentMovingBlock());
    private static final List<RenderType> ITEM = List.of(net.minecraft.client.renderer.rendertype.RenderTypes.entitySolid(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS), Sheets.cutoutBlockSheet(), Sheets.translucentBlockItemSheet());
    private static final ModelProperty<Integer> MASONRY_PHASE = new ModelProperty<>();
    private static final ModelProperty<Integer> FASCIA_SEAMS = new ModelProperty<>();
    private static final ModelProperty<Integer> GLASS_CAPS = new ModelProperty<>();
    private static final int MASONRY_PERIOD = 4;

    private record Atlas(String resource, int width, int height, int layer) {}
    private record MeshKey(UrbanModel owner, UrbanCell.Draw draw, int variant) {}
    // One generation per reload. Neither late chunk workers nor held-item variants
    // can repopulate the next generation with old atlas sprites.
    private static final class MeshPool {
        final Cache<MeshKey, Mesh> world = cache(RenderBudget.URBAN_FACES);
        final Cache<MeshKey, Mesh> walls = cache(RenderBudget.MASONRY_FACES);
        private static Cache<MeshKey, Mesh> cache(int limit) {
            return CacheBuilder.newBuilder().maximumWeight(limit).concurrencyLevel(2)
                    .weigher((MeshKey k, Mesh v) -> Math.max(1, v.all.size())).build();
        }
    }
    private static volatile MeshPool generation = new MeshPool();
    static void beginReload() { generation = new MeshPool(); ApartmentFinish.reload(); }
    // Each polygon is [atlas index, points]. A point contains x, y, z, u, v in model units and texels.
    private record Geometry(Atlas[] atlases, PackedPolygons[] meshes, Map<Integer, byte[]> detail) {}
    private static final class Assets {
        static final Geometry GEOMETRY = UrbanParts.read("geometry", Geometry.class);
        static final Geometry STREET = UrbanParts.read("street_geometry", Geometry.class);
    }

    record Source(String family) implements com.l1ght.samidare.client.model.SceneSource.Factory {
        @Override
        public SceneModel bake(com.l1ght.samidare.client.model.SceneSource.Context context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                               ModelState state, ItemOverrides overrides) {
            boolean street = StreetKit.blocks().containsKey(family);
            var geometry = street ? Assets.STREET : Assets.GEOMETRY;
            var pages = new TextureAtlasSprite[geometry.atlases().length];
            var needed = new BitSet(pages.length);
            if (street) {
                StreetKit.forEachVisualMesh(family, mesh -> {
                    var polygons = geometry.meshes[mesh];
                    for (int i = 0; i < polygons.size(); i++) needed.set(polygons.page(i));
                });
            } else {
                // Legacy assembly cells can combine components from several unrelated families.
                needed.set(0, pages.length);
            }
            for (int i = needed.nextSetBit(0); i >= 0; i = needed.nextSetBit(i+1)) {
                pages[i] = sprites.apply(context.getMaterial("page" + i));
            }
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
    private final MeshPool meshes;
    private final boolean glassCorner, graded;
    private record Inventory(Mesh mesh, List<RenderType> layers, List<SceneModel> passes) {}
    private final int[][] itemCells;
    private volatile Inventory inventory;
    private final List<RenderType> worldLayers;
    private final boolean street;
    private final boolean masonry;
    private final SceneLayers streetLayers;
    private final Geometry geometry;

    private UrbanModel(String family, TextureAtlasSprite[] sprites, TextureAtlasSprite particle, ItemTransforms transforms, ItemOverrides overrides) {
        this(family, sprites, particle, transforms, overrides, null, generation);
    }

    private UrbanModel(String family, TextureAtlasSprite[] sprites, TextureAtlasSprite particle, ItemTransforms transforms,
                       ItemOverrides fallback, String heldRecipe, MeshPool pool) {
        meshes = pool;
        this.sprites = sprites;
        this.particle = particle;
        this.transforms = transforms;
        var entry = StreetKit.blocks().get(family);
        street = entry != null;
        // Discrete high-frequency street paint benefits from mip filtering even with model LOD off.
        worldLayers = switch (family) {
            case "city_mark_diagonal", "city_mark_diagonal_cross", "city_mark_crosswalk_join" -> PAINT;
            default -> WORLD;
        };
        masonry = street && (family.startsWith("garden_wall_") || family.startsWith("yard_wall_gate_pier_"));
        geometry = street ? Assets.STREET : Assets.GEOMETRY;
        glassCorner = family.equals("street_glass_corner");
        graded = street && geometry.detail != null && entry.forms().stream().anyMatch(form ->
                form.cells().stream().anyMatch(cell -> geometry.detail.containsKey(cell.mesh())));
        if (street) {
            var used = new boolean[3];
            for (int page = 0; page < sprites.length; page++) {
                if (sprites[page] != null) used[geometry.atlases[page].layer] = true;
            }
            var layers = new ArrayList<RenderType>(3);
            for (int i = 0; i < used.length; i++) if (used[i]) layers.add(worldLayers.get(i));
            streetLayers = SceneLayers.of(layers);
            overrides = ItemOverrides.EMPTY;
            // The original crossing starts with a clipped edge. Preview a complete paint
            // sample without changing world placement, saved part IDs or brush order.
            String preview = switch (family) {
                case "city_mark_diagonal" -> "tile_33";
                case "city_mark_diagonal_cross" -> "tile_09";
                default -> entry.defaultForm();
            };
            var cells = entry.forms().stream().filter(form -> form.name().equals(preview)).findFirst().orElseThrow().cells();
            itemCells = cells.stream().map(c -> new int[]{c.at()[0], c.at()[1], c.at()[2], c.mesh()}).toArray(int[][]::new);
            return;
        }
        streetLayers = SceneLayers.none();
        var spec = UrbanParts.families().get(family);
        String defaultRecipe = family + '/' + spec.defaultState();
        var source = UrbanParts.recipe(heldRecipe == null ? defaultRecipe : heldRecipe);
        overrides = heldRecipe == null ? new ItemOverrides() {
            private final Map<String, SceneModel> variants = new ConcurrentHashMap<>();

            @Override
            public SceneModel resolve(SceneModel model, ItemStack stack, ClientLevel level, LivingEntity entity, int seed) {
                String key = UrbanBlock.recipeFrom(stack);
                var part = UrbanParts.recipe(key);
                if (part == null || !family.equals(part.family()) || defaultRecipe.equals(key)) {
                    return fallback.resolve(model, stack, level, entity, seed);
                }
                return variants.computeIfAbsent(key, k -> new UrbanModel(family, sprites, particle, transforms, fallback, k, meshes));
            }
        } : ItemOverrides.EMPTY;
        itemCells = source.cells();
    }

    // World and inventory variants can bake separately. Only a request for the inventory
    // representation needs the centred, scaled copy of the entire assembly.
    private Inventory inventory() {
        var result = inventory;
        if (result != null) return result;
        synchronized (this) {
            if (inventory == null) {
                var mesh = item(itemCells);
                var layers = itemLayers(mesh);
                List<SceneModel> passes = layers.size() > 1
                        ? layers.stream().<SceneModel>map(layer -> new ItemLayer(this, layer, mesh.at(ITEM.indexOf(layer)))).toList()
                        : List.of(this);
                inventory = new Inventory(mesh, layers, passes);
            }
            return inventory;
        }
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
        if (ApartmentFinish.accepts(state)) return ApartmentFinish.lookup(pos, incoming);
        if (graded) {
            if (incoming.has(StreetDetail.DETAIL)) return incoming;
            return StreetDetail.with(incoming, SectionLod.tier(pos));
        }
        if (glassCorner) {
            // Identical, including facing and reflection: only then do both corner posts coincide.
            var actual = level.getBlockState(pos); // Reflection wrappers bake the unreflected base state.
            if (actual.getBlock() != state.getBlock()) return incoming;
            int caps = (level.getBlockState(pos.below()) == actual ? 1 : 0)
                    | (level.getBlockState(pos.above()) == actual ? 2 : 0);
            return caps == 0 ? incoming : incoming.derive().with(GLASS_CAPS, caps).build();
        }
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
        if (street || !(level.getBlockEntity(pos) instanceof UrbanCell cell)) return incoming;
        ModelData data = cell.getModelData();
        return cell.hasRoofBacking() ? RoofWallModel.withSupport(level, pos, data) : data;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
        if (state == null) return side == null ? inventory().mesh.at(layer == null ? -1 : ITEM.indexOf(layer)) : List.of();
        int index = layer == null ? -1 : worldLayers.indexOf(layer);
        if (layer != null && index < 0) return List.of();
        if (state.getBlock() instanceof StreetBlock block) {
            if (side != null) return List.of();
            Integer phase = masonry ? data.get(MASONRY_PHASE) : null;
            var draw = new UrbanCell.Draw(block.mesh(state), block.turns(state));
            int variant = 0;
            if (graded && data.has(StreetDetail.DETAIL) && geometry.detail.containsKey(draw.mesh())) {
                Tier tier = data.get(StreetDetail.DETAIL);
                if (tier != Tier.FULL) variant = 1 + tier.ordinal();
            } else if (glassCorner && data.has(GLASS_CAPS)) {
                variant = -data.get(GLASS_CAPS);
            }
            var mesh = bake(draw, phase, variant);
            var quads = mesh.at(index);
            if (block.modularCanopy() || data.has(FASCIA_SEAMS)) {
                int seams = data.has(FASCIA_SEAMS) ? data.get(FASCIA_SEAMS) : 0;
                // Only cull exactly shared boundary faces; keep the top, soffit and actual end caps.
                return quads.stream().filter(quad -> !coveredCanopyFace(quad, block.modularCanopy(), seams)).toList();
            }
            if (ApartmentFinish.accepts(state)) return RoofWallModel.finishApartment(quads, data);
            String marker = block.wallSkin();
            return marker != null && RoofWallModel.hasSupport(data) && layer != net.minecraft.client.renderer.rendertype.RenderTypes.translucentMovingBlock()
                    ? RoofWallModel.inheritWindowWall(quads, data, marker) : quads;
        }
        if (side != null && (!side.getAxis().isHorizontal() || !RoofWallModel.hasSupport(data))) return List.of();
        var pieces = data.get(UrbanCell.GEOMETRY);
        if (pieces == null || pieces.isEmpty()) return List.of();
        if (pieces.size() == 1) return RoofWallModel.inheritGeneral(bake(pieces.getFirst()).at(index), data, side);
        var quads = new ArrayList<BakedQuad>();
        for (var draw : pieces) quads.addAll(bake(draw).at(index));
        return RoofWallModel.inheritGeneral(quads, data, side);
    }

    private static boolean coveredCanopyFace(BakedQuad quad, boolean roof, int seams) {
        var side = quad.direction();
        if (side.getAxis().isVertical() || !roof && (seams & 1 << side.get2DDataValue()) == 0) return false;
        int index = side.getAxis() == Direction.Axis.X ? 0 : 2;
        float boundary = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
        float minY = Float.POSITIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        int[] vertices = com.l1ght.samidare.client.model.Quad261.unpack(quad);
        for (int i = 0; i < 4; i++) {
            int offset = i * Quad261.STRIDE + Quad261.POSITION;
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
    public SceneLayers getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        if (street) return streetLayers;
        var components = data.get(UrbanCell.GEOMETRY);
        if (components == null || components.isEmpty()) return SceneLayers.none();
        var layers = new ArrayList<RenderType>(3);
        for (int i = 0; i < WORLD.size(); i++) {
            for (var draw : components) if (!bake(draw).at(i).isEmpty()) {
                layers.add(WORLD.get(i));
                break;
            }
        }
        return SceneLayers.of(layers);
    }

    // ItemRenderer asks each pass for quads with a null layer. Returning the full
    // assembly for every type paints translucent and cutout faces as solid first.
    private static final class ItemLayer extends SceneDecorator<UrbanModel> {
        private final List<RenderType> type;
        private final List<BakedQuad> faces;
        ItemLayer(UrbanModel parent, RenderType type, List<BakedQuad> faces) {
            super(parent);
            this.type = List.of(type);
            this.faces = faces;
        }
        @Override public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) { return type; }
        @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
            return side == null ? faces : List.of();
        }
        @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random,
                                                  ModelData data, RenderType layer) {
            return side == null && (layer == null || type.contains(layer)) ? faces : List.of();
        }
    }

    @Override public List<SceneModel> getRenderPasses(ItemStack stack, boolean fabulous) { return inventory().passes; }
    @Override public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) { return inventory().layers; }
    @Override public boolean useAmbientOcclusion() { return street; }
    @Override public boolean isGui3d() { return true; }
    @Override public boolean usesBlockLight() { return true; }
    @Override public boolean isCustomRenderer() { return false; }
    @Override public TextureAtlasSprite getParticleIcon() { return particle; }
    @Override public ItemTransforms getTransforms() { return transforms; }
    @Override public ItemOverrides getOverrides() { return overrides; }

    private Mesh joinGlass(Mesh source, int flags) {
        // This profile has six viewing quads and two end caps. A changed mesh must opt in again.
        if (source.all.size() != 8 || source.transparent.size() != 8) return source;
        var panes = source.transparent.stream().filter(q -> switch (q.direction()) {
            case DOWN -> (flags & 1) == 0;
            case UP -> (flags & 2) == 0;
            default -> true;
        }).toList();
        return panes.size() == 8 - Integer.bitCount(flags)
                ? new Mesh(source.solid, source.cutout, panes, panes) : source;
    }

    // Share the original baked quads and their normals, UVs and sprite identities (including PBR).
    // Source polygons may expand to multiple triangles. Fail back to full if the bake skipped any.
    private Mesh simplify(Mesh source, int idx, int flags) {
        var polygons = geometry.meshes[idx];
        byte[] groups = geometry.detail.get(idx);
        if (groups.length != polygons.size()) return source;
        int[] offset = new int[3];
        var result = new MeshBuilder();
        for (int i = 0; i < groups.length; i++) {
            int layer = geometry.atlases[polygons.page(i)].layer;
            int n = polygons.vertices(i);
            int end = offset[layer] + (n == 4 ? 1 : n - 2);
            if (end > source.at(layer).size()) return source;
            if (groups[i] == 0 || groups[i] > flags || layer == 2) {
                for (int j = offset[layer]; j < end; j++) result.layers.get(layer).add(source.at(layer).get(j));
            }
            offset[layer] = end;
        }
        for (int layer = 0; layer < 3; layer++) if (offset[layer] != source.at(layer).size()) return source;
        var reduced = result.finish();
        return reduced.all.isEmpty() || reduced.all.size() == source.all.size() ? source : reduced;
    }

    private Mesh bake(UrbanCell.Draw draw) {
        return bake(draw, null, 0);
    }

    private Mesh bake(UrbanCell.Draw draw, Integer phase, int variant) {
        // A reduced mesh or joined glass can be a hit even after the full mesh is evicted.
        // As before, only full masonry uses the position-dependent UV phase.
        boolean wall = phase != null && variant == 0;
        var cache = wall ? meshes.walls : meshes.world;
        var key = new MeshKey(this, draw, wall ? phase : variant);
        var hit = cache.getIfPresent(key);
        if (hit != null) return hit;
        try {
            return cache.get(key, () -> variant == 0 ? buildMesh(draw, phase)
                    : variant < 0 ? joinGlass(bake(draw), -variant) : simplify(bake(draw), draw.mesh(), variant - 1));
        } catch (java.util.concurrent.ExecutionException failure) {
            throw new IllegalStateException("Could not bake urban quads", failure);
        }
    }

    private Mesh buildMesh(UrbanCell.Draw draw, Integer phase) {
        var layer = new MeshBuilder();
        append(layer, draw.mesh(), draw.turns(), 0, 0, 0, 1, false, phase);
        return layer.finish();
    }

    private void append(MeshBuilder out, int idx, int turns, float x, float y, float z, float size, boolean item,
                        Integer masonryPhase) {
        var polygons = geometry.meshes()[idx];
        for (int face = 0; face < polygons.size(); face++) {
            int atlas = polygons.page(face), count = polygons.vertices(face);
            // The builder is local to this bake, never shared between chunk workers.
            if (count > out.scratch.length) out.scratch = new float[count][PackedPolygons.STRIDE];
            var vertices = out.scratch;
            int offset = polygons.start(face);
            for (int n = 0; n < count; n++, offset += PackedPolygons.STRIDE) {
                float px = polygons.get(offset) / 16, pz = polygons.get(offset + 2) / 16;
                for (int t = 0; t < (turns & 3); t++) {
                    float old = px;
                    px = pz;
                    pz = 1 - old;
                }
                float base = item ? .5f : 0;
                vertices[n][0] = base + (px + x) / size;
                vertices[n][1] = base + (polygons.get(offset + 1) / 16 + y) / size;
                vertices[n][2] = base + (pz + z) / size;
                vertices[n][3] = polygons.get(offset + 3);
                vertices[n][4] = polygons.get(offset + 4);
            }
            if (masonryPhase != null && geometry.atlases()[atlas].resource().startsWith("block/street_kit/yard_masonry_")
                    && vertices[0][1] != vertices[2][1]) {
                int axis = vertices[0][0] == vertices[2][0] ? 2 : 0;
                int column = masonryPhase / (axis == 0 ? 1 : MASONRY_PERIOD) % MASONRY_PERIOD;
                int row = masonryPhase / (MASONRY_PERIOD * MASONRY_PERIOD);
                int texels = geometry.atlases()[atlas].width() / MASONRY_PERIOD;
                for (int i = 0; i < count; i++) {
                    var vertex = vertices[i];
                    vertex[3] = (column + vertex[axis]) * texels;
                    vertex[4] += row * texels;
                }
            }
            if (count == 4) {
                addQuad(out, atlas, vertices[0], vertices[1], vertices[2], vertices[3]);
            } else {
                for (int n = 1; n + 1 < count; n++) addQuad(out, atlas, vertices[0], vertices[n], vertices[n+1], vertices[n+1]);
            }
        }
    }

    private void addQuad(MeshBuilder out, int atlas, float[] a, float[] b, float[] c, float[] d) {
        var normal = out.normal.set(b[0]-a[0], b[1]-a[1], b[2]-a[2]).cross(c[0]-a[0], c[1]-a[1], c[2]-a[2]);
        if (normal.lengthSquared() < 1e-16f) {
            normal.set(c[0]-a[0], c[1]-a[1], c[2]-a[2]).cross(d[0]-a[0], d[1]-a[1], d[2]-a[2]);
            if (normal.lengthSquared() < 1e-16f) return;
        }
        normal.normalize();
        var page = geometry.atlases()[atlas];
        var sprite = sprites[atlas];
        var builder = out.consumer;
        com.l1ght.samidare.client.model.Mesh261.material(builder, sprite, page.layer());
        builder.setDirection(Direction.getApproximateNearest(normal.x, normal.y, normal.z));
        builder.setTintIndex(-1);
        builder.setShade(true);
        builder.setAmbientOcclusion(street && page.layer() == 0);
        for (int corner = 0; corner < 4; ++corner) {
            var v = switch (corner) { case 0 -> a; case 1 -> b; case 2 -> c; default -> d; };
            builder.addVertex(v[0],v[1],v[2]).setColor(255,255,255,255)
                    .setUv(sprite.getU(v[3]/page.width()), sprite.getV(v[4]/page.height()))
                    .setUv2(0,0).setNormal(normal.x, normal.y, normal.z);
        }
        out.layers.get(page.layer()).add(builder.bakeQuad());
    }

    private static final class MeshBuilder {
        float[][] scratch = new float[4][PackedPolygons.STRIDE];
        final Vector3f normal = new Vector3f();
        // bakeQuad clones and clears this consumer's vertex buffer after each completed quad.
        final QuadBakingVertexConsumer consumer = new QuadBakingVertexConsumer();
        final List<List<BakedQuad>> layers = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        Mesh finish() {
            var solid = List.copyOf(layers.get(0));
            var cutout = List.copyOf(layers.get(1));
            var glass = List.copyOf(layers.get(2));
            int size = solid.size() + cutout.size() + glass.size();
            return new Mesh(solid, cutout, glass, size == solid.size() ? solid : size == cutout.size() ? cutout
                    : size == glass.size() ? glass : layers.stream().flatMap(List::stream).toList());
        }
    }
}
