package com.l1ght.samidare.client.model;

import java.util.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** Geometry grouped by render layer and cull side. Retain the authored order for inventory and preview draws. */
public final class SceneMesh extends BakedModelWrapper<BakedModel> {
    private final Map<RenderType, Map<Direction, List<BakedQuad>>> layers = new LinkedHashMap<>();
    private final Map<Direction, List<BakedQuad>> all = new HashMap<>();
    private ChunkRenderTypeSet types;
    public SceneMesh(BakedModel base) { super(base); }
    public void add(RenderType layer, Direction side, BakedQuad quad) {
        layers.computeIfAbsent(layer, k -> new HashMap<>()).computeIfAbsent(side, k -> new ArrayList<>()).add(quad);
        all.computeIfAbsent(side, k -> new ArrayList<>()).add(quad);
    }
    public SceneMesh finish() {
        types = ChunkRenderTypeSet.of(layers.keySet());
        return this;
    }
    @Override public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) { return types; }
    @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        var faces = type == null ? all : layers.get(type);
        return faces == null ? List.of() : faces.getOrDefault(side, List.of());
    }
}
