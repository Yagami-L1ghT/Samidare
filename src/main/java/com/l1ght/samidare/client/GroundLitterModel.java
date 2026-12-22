package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.GroundLitterBlock;
import com.l1ght.samidare.block.GroundLitterBlock.Material;
import com.l1ght.samidare.block.GroundLitterBlock.Mound;
import com.l1ght.samidare.block.Shape;
import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import com.l1ght.samidare.client.model.SceneModel;
import com.l1ght.samidare.client.model.ModelIdentifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import com.l1ght.samidare.client.model.SceneLayers;
import net.neoforged.neoforge.client.event.ModelEvent;
import com.l1ght.samidare.client.model.SceneDecorator;
import com.l1ght.samidare.client.model.QuadTransformers;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class GroundLitterModel extends SceneDecorator<SceneModel> {
    private static final ModelProperty<List<BakedQuad>> GEOMETRY = new ModelProperty<>();
    private static final SceneLayers CUTOUT = SceneLayers.of(net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock());
    private static final String[] DENSITY = {"sparse", "dense"};
    // The two touching quarters in the north-facing strip's UV order after each quarter turn.
    private static final int[][] EDGE_QUARTERS = {{0, 1}, {1, 3}, {3, 2}, {2, 0}};
    private static final int[][] ROTATED_QUARTERS = {{0, 1, 2, 3}, {2, 0, 3, 1}, {3, 2, 1, 0}, {1, 3, 0, 2}};
    private static final int UNIT = GroundLitterBlock.SURFACE_UNIT;
    private static final int[] EDGE_DROP = {4, 2, 0, 0};
    private static final List<String> PARTS = partNames();
    private final Geometry geometry;

    private GroundLitterModel(SceneModel original, Geometry geometry) {
        super(original);
        this.geometry = geometry;
    }

    static void registerModels(com.l1ght.samidare.client.model.SceneBake261.Register event) {
        for (String name : PARTS) event.register(resource(name));
    }

    static void wrap(com.l1ght.samidare.client.model.SceneBake261.Bake event) {
        var parts = new HashMap<String, List<BakedQuad>>();
        for (String name : PARTS) {
            SceneModel model = event.getModels().get(resource(name));
            if (model != null) parts.put(name, List.copyOf(model.getQuads(null, null, RandomSource.create(0), ModelData.EMPTY, null)));
        }
        var geometry = new Geometry(Map.copyOf(parts));
        event.getModels().replaceAll((id, model) -> id.id().getNamespace().equals(Samidare.MOD_ID)
                && id.id().getPath().startsWith("ground_litter_") && !id.variant().equals("inventory")
                ? new GroundLitterModel(model, geometry) : model);
    }

    private static ModelIdentifier resource(String name) {
        return ModelIdentifier.standalone(Identifier.fromNamespaceAndPath(Samidare.MOD_ID, "block/ground_litter/" + name));
    }

    private static List<String> partNames() {
        var names = new ArrayList<String>();
        for (Material material : Material.values()) {
            for (int layer = 1; layer <= GroundLitterBlock.MAX_LAYERS; layer++) {
                String name = layer(material, layer);
                names.add(name);
                for (int q = 0; q < 4; q++) names.add(name + "_q" + q);
            }
            for (String density : DENSITY) {
                String name = edge(material, density);
                names.add(name);
                names.add(name + "_q0");
                names.add(name + "_q1");
            }
            names.add(edge(material, "rise"));
        }
        return List.copyOf(names);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData incoming) {
        if (!(level.getBlockEntity(pos) instanceof GroundLitterBlock.Entity entity)) return incoming;
        Mound mound = entity.mound();
        var quads = new ArrayList<BakedQuad>();
        int turn = Math.floorMod(pos.hashCode(), 4);
        for (int i = 0; i < mound.size(); i++) {
            String model = layer(mound.layer(i), i + 1);
            if (mound.flat()) {
                quads.addAll(geometry.quads(model, turn, mound.height(0) - UNIT));
                continue;
            }
            for (int quarter = 0; quarter < 4; quarter++) {
                int height = mound.height(quarter);
                if (height != 0) quads.addAll(geometry.quads(model + "_q" + ROTATED_QUARTERS[turn][quarter], turn, height - UNIT));
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos nextPos = pos.relative(side);
            if (!(level.getBlockEntity(nextPos) instanceof GroundLitterBlock.Entity neighbor)) continue;
            appendEdge(quads, mound, neighbor.mound(), side, side == Direction.NORTH || side == Direction.WEST ? nextPos : pos);
        }
        return incoming.derive().with(GEOMETRY, List.copyOf(quads)).build();
    }

    private void appendEdge(List<BakedQuad> quads, Mound mound, Mound other, Direction side, BlockPos edgeStart) {
        int turn = Shape.rotY(side) / 90;
        int[] quarters = EDGE_QUARTERS[turn];
        int reverse = side.getAxis() == Direction.Axis.X ? 1 : 2;
        int small = Math.min(mound.size(), other.size());
        boolean dense = small >= 3 || small == 2 && Math.floorMod(edgeStart.hashCode() ^ side.getAxis().ordinal(), 3) == 0;
        String name = edge(mound.top(), DENSITY[dense ? 1 : 0]);
        int drop = EDGE_DROP[small - 1];
        if (mound.flat() && other.flat() && mound.height(0) == other.height(0)) {
            int height = mound.height(0) - UNIT;
            quads.addAll(geometry.quads(name, turn, height - drop));
            if (mound.size() >= 3 && mound.size() > other.size()) quads.addAll(geometry.quads(edge(mound.top(), "rise"), turn, height));
            return;
        }
        for (int half = 0; half < quarters.length; half++) {
            int quarter = quarters[half];
            int height = mound.height(quarter);
            if (height != 0 && height == other.height(quarter ^ reverse)) {
                quads.addAll(geometry.quads(name + "_q" + half, turn, height - UNIT - drop));
            }
        }
    }

    private static String layer(Material material, int number) {
        return material.model + "_layer_" + number;
    }

    private static String edge(Material material, String shape) {
        return material.model + "_edge_" + shape;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType renderType) {
        if (renderType != null && renderType != net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock()) return List.of();
        List<BakedQuad> drawn = data.get(GEOMETRY);
        if (drawn == null) return super.getQuads(state, side, random, data, renderType);
        return side == null ? drawn : List.of();
    }

    @Override
    public SceneLayers getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return CUTOUT;
    }

    private static final class Geometry {
        private final Map<String, List<BakedQuad>> parts;
        private final Map<Placement, List<BakedQuad>> cache = new ConcurrentHashMap<>();

        private Geometry(Map<String, List<BakedQuad>> parts) {
            this.parts = parts;
        }

        private List<BakedQuad> quads(String name, int turn, int lift) {
            return cache.computeIfAbsent(new Placement(name, turn, lift), this::bake);
        }

        private List<BakedQuad> bake(Placement placement) {
            List<BakedQuad> quads = parts.getOrDefault(placement.name(), List.of());
            if (placement.turn() == 0 && placement.lift() == 0) return quads;
            var rotation = new Quaternionf().rotationY(-placement.turn() * (float) Math.PI / 2);
            var center = new Vector3f(.5f, 0, .5f);
            var translation = new Vector3f(center).sub(rotation.transform(new Vector3f(center)))
                    .add(0, (float) placement.lift() / UNIT, 0);
            return QuadTransformers.applying(new Transformation(translation, rotation, null, null)).process(quads);
        }
    }

    private record Placement(String name, int turn, int lift) {}
}
