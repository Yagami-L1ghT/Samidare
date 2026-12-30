package com.l1ght.samidare.client;

import com.google.gson.Gson;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.city.CityFixtureBlock;
import com.l1ght.samidare.city.CityFixtures;
import com.l1ght.samidare.client.sra.SectionLod;
import com.l1ght.samidare.client.sra.StreetDetail;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import com.l1ght.samidare.client.model.ItemOverrides;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import com.l1ght.samidare.client.model.SceneModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.ModelBaker;
import com.l1ght.samidare.client.model.ModelIdentifier;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import com.l1ght.samidare.client.model.SceneLayers;
import net.neoforged.neoforge.client.event.ModelEvent;
import com.l1ght.samidare.client.model.SceneDecorator;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.joml.Vector3f;

final class CityFixtureModel implements SceneModel {
    private static final Gson JSON = new Gson();
    static final net.neoforged.neoforge.client.model.UnbakedModelLoader<com.l1ght.samidare.client.model.SceneSource> LOADER = com.l1ght.samidare.client.model.SceneSource.loader((json, deserializer) -> JSON.fromJson(json, Source.class));
    private static final ModelProperty<CityFixtureBlock.Visual> VISUAL = new ModelProperty<>();
    private static final List<RenderType> BLOCK_LAYERS = List.of(net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock(), net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock(), net.minecraft.client.renderer.rendertype.RenderTypes.translucentMovingBlock());
    static final List<RenderType> ENTITY_LAYERS = List.of(net.minecraft.client.renderer.rendertype.RenderTypes.entitySolid(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS), Sheets.cutoutBlockSheet(), Sheets.translucentBlockItemSheet());
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    static final Set<String> ARTICULATED = Set.of("station_clock_double", "park_swing", "park_seesaw",
            "park_spring_pony", "coin_laundry_stack", "arcade_claw_machine");

    // A model wrapper need not expose its delegate. Keep only the six motion sources, not
    // the entire bakery. Never let an in-progress resource reload affect the live renderer.
    private static final Map<String,CityFixtureModel> pending = new ConcurrentHashMap<>();
    private static volatile Map<String,CityFixtureModel> active = Map.of();

    static void beginReload() { pending.clear(); }

    static void completeReload(ModelEvent.BakingCompleted event) {
        var next = new HashMap<String,CityFixtureModel>();
        var atlas = net.minecraft.client.Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.BLOCKS);
        for (String id : ARTICULATED) {
            var outer = com.l1ght.samidare.client.model.SceneBake261.get(resource(id));
            var model = outer instanceof CityFixtureModel direct ? direct : pending.get(id);
            if (model != null && model.source.id.equals(id) && !model.source.singleCell
                    && atlas.getSprite(model.particle.contents().name()) == model.particle) {
                next.put(id, model);
            } else {
                com.mojang.logging.LogUtils.getLogger().warn("No current Samidare moving model for {} (outer: {})",
                        id, outer.getClass().getName());
            }
        }
        active = Map.copyOf(next);
        pending.clear();
    }

    static CityFixtureModel articulated(String id) { return active.get(id); }

    private record Pose(int[][] cells, Map<String,int[]> moving) {
        int[] moving(String name) {
            return moving == null ? null : moving.get(name);
        }
    }

    record Source(String id, int[] layers, float[][] quads, Map<String,Pose> poses, int[] item, boolean singleCell, int[] cull, byte[] detail)
            implements com.l1ght.samidare.client.model.SceneSource.Factory {
        @Override
        public SceneModel bake(com.l1ght.samidare.client.model.SceneSource.Context context, ModelBaker baker,
                Function<Material,TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
            var atlases = new TextureAtlasSprite[layers.length];
            for (int i = 0; i < atlases.length; i++) atlases[i] = sprites.apply(context.getMaterial("atlas" + i));
            // Single-cell static parts use the same blockstate Y rotation as elements.
            // The original fixture and tabletop renderers already supply their own orientation.
            Direction turn = Direction.NORTH;
            if (singleCell && id != null && (id.startsWith("school/")
                    || id.startsWith("light/") || id.startsWith("district/")
                    || id.startsWith("structure/") || id.startsWith("restaurant/") || id.startsWith("road/")
                    || id.equals("tram/tram_kit_enoden2000_jacobs_bogie"))) {
                var axis = state.transformation().getMatrixCopy().transformDirection(new Vector3f(0, 0, -1));
                turn = Direction.getApproximateNearest(axis.x, axis.y, axis.z);
            }
            var model = new CityFixtureModel(this, atlases, sprites.apply(context.getMaterial("particle")),
                    context.getTransforms(), overrides, turn);
            if (!singleCell && ARTICULATED.contains(id)) pending.put(id, model);
            return model;
        }
    }

    private record Key(CityFixtureBlock.Visual appearance, int cell) {}
    private record MovingKey(String pose, String name) {}
    record Rendered(List<BakedQuad> solid, List<BakedQuad> cutout, List<BakedQuad> translucent, List<BakedQuad> all) {
        List<BakedQuad> layer(int i) {
            return switch (i) {
                case 0 -> solid;
                case 1 -> cutout;
                case 2 -> translucent;
                default -> all;
            };
        }
    }

    // Multi-block fixtures need a scale and centre for their inventory view.
    // Standalone models already use the same local coordinates in both views.
    private record ItemFrame(float x, float y, float z, float scale) {
        static ItemFrame from(Source source) {
            if (source.singleCell) return new ItemFrame(.5f, .5f, .5f, 1);
            var spec = CityFixtures.BY_ID.get(source.id);
            float unit = 1.0f / Math.max(spec.height(), Math.max(spec.width(), spec.depth()));
            return new ItemFrame(spec.width()*.5f, spec.height()*.5f, spec.depth()*.5f, unit);
        }
    }

    private final Source source;
    private final ItemFrame frame;
    private final Direction bakedTurn;
    private final TextureAtlasSprite[] atlases;
    private final TextureAtlasSprite particle;
    private final ItemTransforms transforms;
    private final ItemOverrides overrides;
    private final SceneLayers worldLayers;
    private final List<RenderType> itemLayers;
    private volatile Rendered inventory;
    private volatile DetailViews details;
    private record DetailViews(List<BakedQuad> medium, List<BakedQuad> distant) {}

    // Optional authored detail flags. Share the already baked solid quads instead of
    // baking two new models; the basket and spokes always keep their cutout pass.
    private List<BakedQuad> solids(StreetDetail.Tier tier) {
        var full = held().solid();
        if (tier == null || tier == StreetDetail.Tier.FULL || source.detail.length != source.quads.length) return full;
        var cache = details;
        if (cache == null) synchronized (this) {
            cache = details;
            if (cache == null) {
                var medium = new ArrayList<BakedQuad>();
                var distant = new ArrayList<BakedQuad>();
                int index = 0;
                for (int face : source.item) {
                    if (source.layers[(int)source.quads[face][0]] != 0) continue;
                    var quad = full.get(index++);
                    int part = source.detail[face];
                    if (part != 1) medium.add(quad);
                    if (part != 1 && part != 2) distant.add(quad);
                }
                details = cache = new DetailViews(List.copyOf(medium),List.copyOf(distant));
            }
        }
        return tier == StreetDetail.Tier.MEDIUM ? cache.medium : cache.distant;
    }
    private volatile List<List<BakedQuad>> cellSides;
    private final boolean lamp;
    private final List<SceneModel> itemPasses;
    private final Map<Key,Rendered> baked = new ConcurrentHashMap<>();
    private final Map<MovingKey,Rendered> moving = new ConcurrentHashMap<>();

    private CityFixtureModel(Source source, TextureAtlasSprite[] atlases, TextureAtlasSprite particle,
            ItemTransforms transforms, ItemOverrides overrides, Direction bakedTurn) {
        this.bakedTurn = bakedTurn;
        this.lamp = source.singleCell && source.id != null && source.id.startsWith("light/");
        this.source = source;
        this.frame = ItemFrame.from(source);
        this.atlases = atlases;
        this.particle = particle;
        this.transforms = transforms;
        this.overrides = overrides;
        int[] layers = java.util.Arrays.stream(source.layers).distinct().toArray();
        worldLayers = SceneLayers.of(java.util.Arrays.stream(layers).mapToObj(BLOCK_LAYERS::get).toList());
        itemLayers = java.util.Arrays.stream(layers).mapToObj(ENTITY_LAYERS::get).toList();
        // ItemRenderer requests quads without a layer. Drawing the whole glass in both
        // passes would first paint its transparent walls as solid over the drink.
        itemPasses = layers.length > 1
                ? java.util.Arrays.stream(layers).<SceneModel>mapToObj(i -> new ItemLayer(this,i)).toList()
                : List.of(this);
    }

    // A world model (including the motion source) need never build an inventory mesh.
    private Rendered held() {
        var result = inventory;
        if (result != null) return result;
        synchronized (this) {
            if (inventory == null) inventory = render(source.item, bakedTurn, true);
            return inventory;
        }
    }

    // Optional cull indices belong only to solid, single-cell meshes. Partition
    // the already baked faces once, after rotation. Items still use all faces.
    private List<List<BakedQuad>> cellSides() {
        var result = cellSides;
        if (result != null) return result;
        synchronized (this) {
            if (cellSides == null) {
                var buckets = new ArrayList<List<BakedQuad>>(7);
                for (int i = 0; i < 7; i++) buckets.add(new ArrayList<>());
                var faces = held().all();
                var boundary = new java.util.BitSet(faces.size());
                for (int index : source.cull) boundary.set(index);
                for (int i = 0; i < faces.size(); i++) {
                    var face = faces.get(i);
                    buckets.get(boundary.get(i) ? face.direction().ordinal() : 6).add(face);
                }
                cellSides = buckets.stream().map(List::copyOf).toList();
            }
            return cellSides;
        }
    }

    private static final class ItemLayer extends SceneDecorator<CityFixtureModel> {
        private final List<RenderType> type;
        private final int layer;

        ItemLayer(CityFixtureModel parent, int layer) {
            super(parent);
            type = List.of(ENTITY_LAYERS.get(layer));
            this.layer = layer;
        }

        @Override public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) { return type; }
        @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
            return side == null ? originalModel.held().layer(layer) : List.of();
        }
        @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random,
                                                  ModelData data, RenderType layer) {
            return layer == null || type.contains(layer) ? getQuads(state,side,random) : List.of();
        }
    }

    @Override public List<SceneModel> getRenderPasses(ItemStack stack, boolean fabulous) { return itemPasses; }

    static ModelIdentifier resource(String id) {
        return ModelIdentifier.standalone(CityFixtures.id("block/city_015/" + id));
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData incoming) {
        if (source.singleCell && source.detail != null && !incoming.has(StreetDetail.DETAIL))
            return StreetDetail.with(incoming, SectionLod.tier(pos));
        if (source.singleCell || !(state.getBlock() instanceof CityFixtureBlock block)) return incoming;
        return incoming.derive().with(VISUAL, block.appearance(level, pos, state)).build();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
        if (state != null && source.singleCell && source.cull != null) {
            if (layer != null && layer != net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock() && layer != ENTITY_LAYERS.get(0)) return List.of();
            return cellSides().get(side == null ? 6 : side.ordinal());
        }
        if (side != null) return List.of();
        // A standalone tabletop asset is already in local block space. No fixture ID,
        // pose cache, or world lookup is needed to reuse its baked faces.
        if (source.singleCell) {
            if (layer == null) return held().all();
            if (source.detail != null && state != null && layer == net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock())
                return solids(data.get(StreetDetail.DETAIL));
            int index = BLOCK_LAYERS.indexOf(layer);
            if (index < 0) index = ENTITY_LAYERS.indexOf(layer);
            return index < 0 ? List.of() : held().layer(index);
        }
        if (state == null || !(state.getBlock() instanceof CityFixtureBlock block)) {
            int index = layer == null ? -1 : ENTITY_LAYERS.indexOf(layer);
            if (index < 0 && layer != null) index = BLOCK_LAYERS.indexOf(layer);
            return layer != null && index < 0 ? List.of() : held().layer(index);
        }
        int index = layer == null ? -1 : BLOCK_LAYERS.indexOf(layer);
        if (layer != null && index < 0) return List.of();
        var appearance = data.get(VISUAL);
        if (appearance == null) {
            appearance = new CityFixtureBlock.Visual(block.modelPose(state), state.getValue(CityFixtureBlock.FACING), 0);
        }
        return baked.computeIfAbsent(new Key(appearance,block.part(state)), this::build)
                .layer(index);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return getQuads(state, side, random, ModelData.EMPTY, null);
    }

    @Override
    public SceneLayers getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return worldLayers;
    }

    @Override
    public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) {
        return itemLayers;
    }

    @Override public boolean useAmbientOcclusion() { return false; }
    @Override public boolean isGui3d() { return true; }
    @Override public boolean usesBlockLight() { return true; }
    @Override public boolean isCustomRenderer() { return false; }
    @Override public TextureAtlasSprite getParticleIcon() { return particle; }
    @Override public ItemTransforms getTransforms() { return transforms; }
    @Override public ItemOverrides getOverrides() { return overrides; }

    private Rendered build(Key key) {
        var visual = key.appearance;
        var pose = source.poses.get(visual.pose());
        if (!visual.pose().equals("sand_surface")) return render(pose.cells[key.cell], visual.facing(), false);
        var layers = new Layers();
        add(layers, pose.cells[0], Direction.NORTH, false);
        int mask = visual.details();
        for (int i = 0; i < 4; i++) {
            int previous = (i+3)%4;
            if ((mask & 1 << i) != 0) add(layers, source.poses.get("wood_edge").cells[0], SIDES[i], false);
            String corner = (mask & (1 << i | 1 << previous)) != 0 ? "wood_corner"
                    : (mask & 1 << (previous+4)) != 0 ? "inside_corner" : null;
            if (corner != null) add(layers, source.poses.get(corner).cells[0], SIDES[i], false);
        }
        return layers.freeze();
    }

    private Rendered moving(String phase, String group) {
        return moving.computeIfAbsent(new MovingKey(phase,group), key ->
                render(source.poses.get(key.pose).moving(key.name), Direction.NORTH, false));
    }

    Rendered movingBetween(String from, String to, String group, float progress) {
        if (progress >= 1 || from.equals(to) || !source.poses.containsKey(from)) return moving(to,group);
        var a = source.poses.get(from).moving(group);
        var b = source.poses.get(to).moving(group);
        if (a == null || b == null || a.length != b.length || java.util.Arrays.equals(a,b)) return moving(to,group);
        var quads = new Layers();
        for (int i = 0; i < a.length; i++) {
            float[] toQuad = source.quads[b[i]];
            quads.add(source.layers[(int)toQuad[0]], quad(quads, toQuad, 0, false, source.quads[a[i]], progress));
        }
        return quads.freeze();
    }

    private Rendered render(int[] faces, Direction orientation, boolean item) {
        var layers = new Layers();
        add(layers, faces, orientation, item);
        return layers.freeze();
    }

    private void add(Layers out, int[] faces, Direction orientation, boolean item) {
        if (faces == null) return;
        int turns = Shape.rotY(orientation) / 90;
        for (int face : faces) {
            float[] q = source.quads[face];
            out.add(source.layers[(int)q[0]], quad(out, q, turns, item, null, 1));
        }
    }

    private BakedQuad quad(Layers out, float[] face, int turns, boolean item, float[] from, float progress) {
        var sprite = atlases[(int)face[0]];
        var positions = out.positions;
        for (int i = 0; i < positions.length; i++) {
            int j = 3 + 5*i;
            float x = coordinate(face,from,j,progress);
            float y = coordinate(face,from,j+1,progress);
            float z = coordinate(face,from,j+2,progress);
            if (item && !source.singleCell) {
                x = .5f + (x - frame.x)*frame.scale;
                y = .5f + (y - frame.y)*frame.scale;
                z = .5f + (z - frame.z)*frame.scale;
            }
            for (int turn = 0; turn < turns; turn++) {
                float previous = x;
                x = 1-z;
                z = previous;
            }
            positions[i].set(x,y,z);
        }
        var normal = out.normal.set(positions[1]).sub(positions[0]).cross(out.edge.set(positions[2]).sub(positions[0]));
        if (normal.lengthSquared() < 1e-12f) normal.set(0,1,0);
        else normal.normalize();
        var baker = out.baker;
        com.l1ght.samidare.client.model.Mesh261.material(baker, sprite, source.layers[(int)face[0]]);
        baker.setDirection(Direction.getApproximateNearest(normal.x,normal.y,normal.z));
        baker.setTintIndex(-1);
        baker.setShade(face[2] != 0);
        baker.setAmbientOcclusion(false);
        baker.setLightEmission((int)face[1]);
        for (int i = 0; i < positions.length; i++) {
            var point = positions[i];
            int j = 6 + 5*i;
            baker.addVertex(point.x,point.y,point.z).setColor(255,255,255,255)
                    .setUv(sprite.getU(face[j]),sprite.getV(face[j+1]))
                    .setNormal(normal.x,normal.y,normal.z);
        }
        return baker.bakeQuad();
    }

    private static float coordinate(float[] q, float[] from, int i, float progress) {
        return from == null ? q[i] : from[i] + progress * (q[i]-from[i]);
    }

    private static final class Layers {
        final Vector3f[] positions = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
        final Vector3f normal = new Vector3f(), edge = new Vector3f();
        final QuadBakingVertexConsumer baker = new QuadBakingVertexConsumer();
        private final List<List<BakedQuad>> groups = List.of(new ArrayList<>(),new ArrayList<>(),new ArrayList<>());
        void add(int layer, BakedQuad quad) { groups.get(layer).add(quad); }
        Rendered freeze() {
            var solid = List.copyOf(groups.get(0));
            var cutout = List.copyOf(groups.get(1));
            var translucent = List.copyOf(groups.get(2));
            int n = solid.size() + cutout.size() + translucent.size();
            return new Rendered(solid, cutout, translucent, n == solid.size() ? solid : n == cutout.size() ? cutout
                    : n == translucent.size() ? translucent : groups.stream().flatMap(List::stream).toList());
        }
    }
}
