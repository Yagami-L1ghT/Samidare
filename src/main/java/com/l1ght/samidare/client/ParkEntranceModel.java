package com.l1ght.samidare.client;

import com.google.gson.Gson;
import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.ParkAccessRailBlock;
import com.l1ght.samidare.block.ParkRampBlock;
import com.l1ght.samidare.block.ParkShrubPlanterBlock;
import com.l1ght.samidare.block.Shape;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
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
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import com.l1ght.samidare.client.model.SceneLayers;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.joml.Vector3f;

/** The connected parts share their authored UVs in world and item models. */
final class ParkEntranceModel implements SceneModel {
    private static final Gson JSON = new Gson();
    static final net.neoforged.neoforge.client.model.UnbakedModelLoader<com.l1ght.samidare.client.model.SceneSource> LOADER = com.l1ght.samidare.client.model.SceneSource.loader((json, deserializer) -> JSON.fromJson(json, Source.class));
    private static final ModelProperty<List<BakedQuad>> GEOMETRY = new ModelProperty<>();
    private static final String[] SIDES = {"north", "east", "south", "west"};
    private static final String[] CORNERS = {"ne", "se", "sw", "nw"};

    record Source(String kind, int textureCount, Map<String,float[][]> parts, int[] leaves, int[] inner)
            implements com.l1ght.samidare.client.model.SceneSource.Factory {
        @Override
        public SceneModel bake(com.l1ght.samidare.client.model.SceneSource.Context context, ModelBaker baker,
                Function<Material,TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
            var tiles = new TextureAtlasSprite[textureCount];
            for (int i = 0; i < tiles.length; i++) tiles[i] = sprites.apply(context.getMaterial("tile" + i));
            return new ParkEntranceModel(this, tiles, sprites.apply(context.getMaterial("particle")),
                    context.getTransforms(), overrides);
        }
    }

    private record Part(String name, int turns, boolean mirror, int variation) {}
    private final Source source;
    private final TextureAtlasSprite[] tiles;
    private final TextureAtlasSprite particle;
    private final ItemTransforms transforms;
    private final ItemOverrides overrides;
    private final boolean cutout;
    private final List<BakedQuad> held;
    private final Map<Part,List<BakedQuad>> parts = new ConcurrentHashMap<>();

    private ParkEntranceModel(Source source, TextureAtlasSprite[] tiles, TextureAtlasSprite particle,
            ItemTransforms transforms, ItemOverrides overrides) {
        this.source = source;
        this.tiles = tiles;
        this.particle = particle;
        this.transforms = transforms;
        this.overrides = overrides;
        cutout = source.kind.equals("planter");
        var shape = new ArrayList<BakedQuad>();
        switch (source.kind) {
            case "planter" -> planter(shape, 0, RandomSource.create(3));
            case "rail" -> rail(shape, 0, false, 0);
            default -> add(shape, "body", 0, false, 0);
        }
        held = List.copyOf(shape);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData incoming) {
        var shape = new ArrayList<BakedQuad>();
        if (state.getBlock() instanceof ParkShrubPlanterBlock planter) {
            planter(shape, planter.connections(level, pos), RandomSource.create(Mth.getSeed(pos)));
        } else if (state.getBlock() instanceof ParkAccessRailBlock) {
            var rail = ParkAccessRailBlock.flat(level, pos, state);
            int turns = Shape.rotY(rail.front()) / 90;
            if (rail.corner()) add(shape, "elbow_" + rail.bend(), turns, false, 0);
            else rail(shape, turns, rail.right(), rail.links());
        } else {
            int turns = Shape.rotY(state.getValue(FacingBlock.FACING)) / 90;
            add(shape, "body", turns, false, 0);
            if (state.getBlock() instanceof ParkRampBlock) {
                if (state.getValue(ParkRampBlock.LEFT_RAIL)) rail(shape, turns, false, ParkAccessRailBlock.rampLinks(level,pos,state,false));
                if (state.getValue(ParkRampBlock.RIGHT_RAIL)) rail(shape, turns, true, ParkAccessRailBlock.rampLinks(level,pos,state,true));
            }
        }
        return incoming.derive().with(GEOMETRY, List.copyOf(shape)).build();
    }

    private void planter(List<BakedQuad> shape, int mask, RandomSource random) {
        add(shape, "body", 0, false, 0);
        int variety = random.nextInt(source.leaves.length) + source.leaves.length * random.nextInt(source.inner.length);
        add(shape, "crown_" + mask, 0, false, variety);
        add(shape, "inner_" + mask, 0, false, variety);
        for (int i = 0; i < 4; i++) {
            boolean shoot = random.nextFloat() < .72f;
            int sprig = random.nextInt(3);
            if ((mask & 1 << i) == 0) {
                add(shape, "edge_" + SIDES[i], 0, false, 0);
                if (shoot) add(shape, "shoot_" + sprig, i, false, 0);
            }
            int edges = 1 << i | 1 << (i + 1) % 4;
            if ((mask & edges) != edges || (mask & 16 << i) != 0) {
                add(shape, "corner_" + CORNERS[i], 0, false, 0);
            }
        }
        for (int i = 0; i < 6; i++) {
            if (random.nextFloat() < .69f) add(shape, "top_" + i, 0, false, 0);
        }
        for (int i = 0; i < 2; i++) {
            if (random.nextFloat() < (i==0 ? .30f : .13f)) {
                add(shape, "flower_" + random.nextInt(2), i * 2, false, 0);
            }
        }
    }

    private void rail(List<BakedQuad> shape, int turns, boolean mirror, int links) {
        add(shape, "rail_post", turns, mirror, 0);
        add(shape, (links & 1) != 0 ? "rail_front" : "rail_front_end", turns, mirror, 0);
        add(shape, (links & 2) != 0 ? "rail_rear" : "rail_rear_end", turns, mirror, 0);
    }

    private void add(List<BakedQuad> shape, String part, int turns, boolean mirror, int variant) {
        shape.addAll(parts.computeIfAbsent(new Part(part, turns, mirror, variant), this::bakePart));
    }

    private List<BakedQuad> bakePart(Part key) {
        var out = new ArrayList<BakedQuad>();
        for (float[] quad : source.parts.get(key.name())) {
            int tile = (int)quad[0];
            if (cutout && tile == source.leaves[0]) tile = source.leaves[key.variation() % source.leaves.length];
            if (cutout && tile == source.inner[0]) tile = source.inner[key.variation() / source.leaves.length];
            TextureAtlasSprite sprite = tiles[tile];
            var points = new Vector3f[4];
            for (int i = 0; i < points.length; i++) {
                int index = 3 + (key.mirror() ? (4 - i) % 4 : i) * 5;
                float x = key.mirror() ? 1 - quad[index] : quad[index];
                float z = quad[index + 2];
                for (int turns = 0; turns < key.turns(); turns++) {
                    float previous = x;
                    x = 1 - z;
                    z = previous;
                }
                points[i] = new Vector3f(x, quad[index + 1], z);
            }
            var normal = new Vector3f(points[1]).sub(points[0]).cross(new Vector3f(points[2]).sub(points[0]));
            if (normal.lengthSquared() < 1e-12f) {
                normal = new Vector3f(points[2]).sub(points[0]).cross(new Vector3f(points[3]).sub(points[0]));
                if (normal.lengthSquared() < 1e-12f) continue;
            }
            normal.normalize();
            var baker = new QuadBakingVertexConsumer();
            com.l1ght.samidare.client.model.Mesh261.material(baker, sprite, cutout ? 1 : 0);
            baker.setDirection(Direction.getApproximateNearest(normal.x, normal.y, normal.z));
            baker.setTintIndex(-1);
            baker.setShade(true);
            baker.setAmbientOcclusion(key.name().equals("body"));
            for (int i = 0; i < points.length; i++) {
                int index = 6 + (key.mirror() ? (4 - i) % 4 : i) * 5;
                var point = points[i];
                baker.addVertex(point.x, point.y, point.z).setColor(255,255,255,255)
                        .setUv(sprite.getU(quad[index]), sprite.getV(quad[index + 1]))
                        .setUv2(0,0).setNormal(normal.x, normal.y, normal.z);
            }
            out.add(baker.bakeQuad());
        }
        return List.copyOf(out);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
        if (side != null) return List.of();
        List<BakedQuad> shape = data.get(GEOMETRY);
        if (shape != null) return shape;
        if (state == null || cutout || source.kind.equals("rail")) return held;
        int turns = Shape.rotY(state.getValue(FacingBlock.FACING)) / 90;
        return parts.computeIfAbsent(new Part("body", turns, false, 0), this::bakePart);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return getQuads(state, side, random, ModelData.EMPTY, null);
    }

    @Override public SceneLayers getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return SceneLayers.of(cutout ? net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock() : net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock());
    }
    @Override public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) {
        return List.of(cutout ? Sheets.cutoutBlockSheet() : net.minecraft.client.renderer.rendertype.RenderTypes.entitySolid(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS));
    }
    @Override public boolean useAmbientOcclusion() { return true; }
    @Override public boolean isGui3d() { return true; }
    @Override public boolean usesBlockLight() { return true; }
    @Override public boolean isCustomRenderer() { return false; }
    @Override public TextureAtlasSprite getParticleIcon() { return particle; }
    @Override public ItemTransforms getTransforms() { return transforms; }
    @Override public ItemOverrides getOverrides() { return overrides; }
}
