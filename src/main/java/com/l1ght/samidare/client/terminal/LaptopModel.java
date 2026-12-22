package com.l1ght.samidare.client.terminal;

import com.l1ght.samidare.terminal.Terminals;
import com.mojang.math.Transformation;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import com.l1ght.samidare.client.model.SceneModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import com.l1ght.samidare.client.model.SceneDecorator;
import com.l1ght.samidare.client.model.QuadTransformers;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import org.joml.Vector3f;

final class LaptopModel extends SceneDecorator<SceneModel> {
    private static final ModelProperty<Float> DESK_OFFSET = new ModelProperty<>();
    private record OffsetQuad(BakedQuad quad, float height) {}
    private final Map<OffsetQuad, BakedQuad> shifted = new ConcurrentHashMap<>();

    private LaptopModel(SceneModel model) { super(model); }

    static void wrap(com.l1ght.samidare.client.model.SceneBake261.Bake event) {
        event.getModels().replaceAll((id, model) ->
                id.id().equals(Terminals.id(Terminals.LAPTOP_ID)) && !id.variant().equals("inventory") ? new LaptopModel(model) : model);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        float offset = Terminals.Laptop.offset(state, level, pos);
        return offset == 0 ? data : data.derive().with(DESK_OFFSET, offset).build();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        var quads = super.getQuads(state, side, random, data, type);
        Float offset = data.get(DESK_OFFSET);
        if (offset == null || quads.isEmpty()) return quads;
        return quads.stream().map(quad -> shifted.computeIfAbsent(new OffsetQuad(quad, offset), key ->
                QuadTransformers.applying(new Transformation(new Vector3f(0, key.height, 0), null, null, null)).process(key.quad))).toList();
    }
}
