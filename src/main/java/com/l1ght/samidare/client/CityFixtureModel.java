package com.l1ght.samidare.client;

import com.google.gson.Gson;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.city.CityFixtureBlock;
import com.l1ght.samidare.city.CityFixtures;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.joml.Vector3f;

final class CityFixtureModel implements BakedModel {
    private static final Gson JSON = new Gson();
    static final IGeometryLoader<Source> LOADER = (json, deserializer) -> JSON.fromJson(json, Source.class);
    private static final ModelProperty<CityFixtureBlock.Visual> VISUAL = new ModelProperty<>();
    private static final List<RenderType> BLOCK_LAYERS = List.of(RenderType.solid(), RenderType.cutout(), RenderType.translucent());
    static final List<RenderType> ENTITY_LAYERS = List.of(Sheets.solidBlockSheet(), Sheets.cutoutBlockSheet(), Sheets.translucentItemSheet());
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private record Pose(int[][] cells, Map<String,int[]> moving) {
        int[] moving(String name) {
            return moving == null ? null : moving.get(name);
        }
    }

    record Source(String id, int[] layers, float[][] quads, Map<String,Pose> poses, int[] item)
            implements IUnbakedGeometry<Source> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker,
                Function<Material,TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
            var atlases = new TextureAtlasSprite[layers.length];
            for (int i = 0; i < atlases.length; i++) atlases[i] = sprites.apply(context.getMaterial("atlas" + i));
            return new CityFixtureModel(this, atlases, sprites.apply(context.getMaterial("particle")),
                    context.getTransforms(), overrides);
        }
    }

    private record Key(CityFixtureBlock.Visual appearance, int cell) {}
    private record MovingKey(String pose, String name) {}
    private record Rendered(List<BakedQuad> solid, List<BakedQuad> cutout, List<BakedQuad> translucent, List<BakedQuad> all) {
        List<BakedQuad> layer(int i) {
            return switch (i) {
                case 0 -> solid;
                case 1 -> cutout;
                case 2 -> translucent;
                default -> all;
            };
        }
    }

    private final Source source;
    private final CityFixtures.Spec spec;
    private final TextureAtlasSprite[] atlases;
    private final TextureAtlasSprite particle;
    private final ItemTransforms transforms;
    private final ItemOverrides overrides;
    private final ChunkRenderTypeSet worldLayers;
    private final List<RenderType> itemLayers;
    private final Rendered held;
    private final Map<Key,Rendered> baked = new ConcurrentHashMap<>();
    private final Map<MovingKey,Rendered> moving = new ConcurrentHashMap<>();

    private CityFixtureModel(Source source, TextureAtlasSprite[] atlases, TextureAtlasSprite particle,
            ItemTransforms transforms, ItemOverrides overrides) {
        this.source = source;
        this.spec = CityFixtures.BY_ID.get(source.id);
        this.atlases = atlases;
        this.particle = particle;
        this.transforms = transforms;
        this.overrides = overrides;
        int[] layers = java.util.Arrays.stream(source.layers).distinct().toArray();
        worldLayers = ChunkRenderTypeSet.of(java.util.Arrays.stream(layers).mapToObj(BLOCK_LAYERS::get).toList());
        itemLayers = java.util.Arrays.stream(layers).mapToObj(ENTITY_LAYERS::get).toList();
        held = render(source.item, Direction.NORTH, true);
    }

    static ModelResourceLocation resource(String id) {
        return ModelResourceLocation.standalone(CityFixtures.id("block/city_015/" + id));
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData incoming) {
        if (!(state.getBlock() instanceof CityFixtureBlock block)) return incoming;
        return incoming.derive().with(VISUAL, block.appearance(level, pos, state)).build();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
        if (side != null) return List.of();
        if (state == null || !(state.getBlock() instanceof CityFixtureBlock block)) {
            return held.layer(layer == null ? -1 : ENTITY_LAYERS.indexOf(layer));
        }
        var appearance = data.get(VISUAL);
        if (appearance == null) {
            appearance = new CityFixtureBlock.Visual(block.modelPose(state), state.getValue(CityFixtureBlock.FACING), 0);
        }
        return baked.computeIfAbsent(new Key(appearance,block.part(state)), this::build)
                .layer(layer == null ? -1 : BLOCK_LAYERS.indexOf(layer));
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return getQuads(state, side, random, ModelData.EMPTY, null);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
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

    List<BakedQuad> moving(String phase, String group, int layer) {
        return moving.computeIfAbsent(new MovingKey(phase,group), key ->
                render(source.poses.get(key.pose).moving(key.name), Direction.NORTH, false)).layer(layer);
    }

    List<BakedQuad> movingBetween(String from, String to, String group, float progress, int layer) {
        if (progress >= 1 || from.equals(to)) return moving(to,group,layer);
        var a = source.poses.get(from).moving(group);
        var b = source.poses.get(to).moving(group);
        if (a == null || b == null || a.length != b.length) return moving(to,group,layer);
        var quads = new ArrayList<BakedQuad>();
        for (int i = 0; i < a.length; i++) {
            float[] toQuad = source.quads[b[i]];
            if (source.layers[(int)toQuad[0]] != layer) continue;
            quads.add(quad(toQuad, 0, false, source.quads[a[i]], progress));
        }
        return quads;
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
            out.add(source.layers[(int)q[0]], quad(q, turns, item, null, 1));
        }
    }

    private BakedQuad quad(float[] face, int turns, boolean item, float[] from, float progress) {
        var sprite = atlases[(int)face[0]];
        var positions = new Vector3f[4];
        float unit = 1.0f / Math.max(spec.height(), Math.max(spec.width(), spec.depth()));
        for (int i = 0; i < positions.length; i++) {
            int j = 3 + 5*i;
            float x = coordinate(face,from,j,progress);
            float y = coordinate(face,from,j+1,progress);
            float z = coordinate(face,from,j+2,progress);
            if (item) {
                x = .5f + (x - spec.width()*.5f)*unit;
                y = .5f + (y - spec.height()*.5f)*unit;
                z = .5f + (z - spec.depth()*.5f)*unit;
            }
            for (int turn = 0; turn < turns; turn++) {
                float previous = x;
                x = 1-z;
                z = previous;
            }
            positions[i] = new Vector3f(x,y,z);
        }
        var normal = new Vector3f(positions[1]).sub(positions[0]).cross(new Vector3f(positions[2]).sub(positions[0]));
        if (normal.lengthSquared() < 1e-12f) normal.set(0,1,0);
        else normal.normalize();
        var baker = new QuadBakingVertexConsumer();
        baker.setSprite(sprite);
        baker.setDirection(Direction.getNearest(normal.x,normal.y,normal.z));
        baker.setTintIndex(-1);
        baker.setShade(face[2] != 0);
        baker.setHasAmbientOcclusion(false);
        int light = (int)face[1]*16;
        for (int i = 0; i < positions.length; i++) {
            var point = positions[i];
            int j = 6 + 5*i;
            baker.addVertex(point.x,point.y,point.z).setColor(255,255,255,255)
                    .setUv(sprite.getU(face[j]),sprite.getV(face[j+1]))
                    .setUv2(light,0).setNormal(normal.x,normal.y,normal.z);
        }
        return baker.bakeQuad();
    }

    private static float coordinate(float[] q, float[] from, int i, float progress) {
        return from == null ? q[i] : from[i] + progress * (q[i]-from[i]);
    }

    private static final class Layers {
        private final List<List<BakedQuad>> groups = List.of(new ArrayList<>(),new ArrayList<>(),new ArrayList<>());
        void add(int layer, BakedQuad quad) { groups.get(layer).add(quad); }
        Rendered freeze() {
            return new Rendered(List.copyOf(groups.get(0)), List.copyOf(groups.get(1)), List.copyOf(groups.get(2)),
                    groups.stream().flatMap(List::stream).toList());
        }
    }
}
