package com.l1ght.samidare.client.model;

import java.util.*;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.l1ght.samidare.client.model.SceneQuad;
import com.l1ght.samidare.client.model.SceneModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** Geometry grouped by render layer and cull side. Retain the authored order for inventory and preview draws. */
public final class SceneMesh extends BakedModelWrapper<SceneModel> {
    private final Map<RenderType, Map<Direction, List<SceneQuad>>> layers = new LinkedHashMap<>();
    private final Map<Direction, List<SceneQuad>> all = new HashMap<>();
    private ChunkRenderTypeSet types;
    public SceneMesh(SceneModel base) { super(base); }
    public void add(RenderType layer, Direction side, SceneQuad quad) {
        layers.computeIfAbsent(layer, k -> new HashMap<>()).computeIfAbsent(side, k -> new ArrayList<>()).add(quad);
        all.computeIfAbsent(side, k -> new ArrayList<>()).add(quad);
    }
    public SceneMesh finish() {
        types = ChunkRenderTypeSet.of(layers.keySet());
        return this;
    }
    @Override public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) { return types; }
    @Override public List<SceneQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        var faces = type == null ? all : layers.get(type);
        return faces == null ? List.of() : faces.getOrDefault(side, List.of());
    }
}
