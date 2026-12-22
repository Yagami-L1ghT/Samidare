package com.l1ght.samidare.client;

import com.l1ght.samidare.client.model.*;
import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.board.WritableSignBlock;
import com.mojang.math.Transformation;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.l1ght.samidare.client.model.SceneQuad;
import com.l1ght.samidare.client.model.SceneModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

final class NameplateMountModel extends BakedModelWrapper<SceneModel> {
    private static final ModelProperty<Float> INSET = new ModelProperty<>();
    private final Map<ShiftedQuad, SceneQuad> shifted = new ConcurrentHashMap<>();
    private record ShiftedQuad(SceneQuad quad, Direction back, float inset) {}

    private NameplateMountModel(SceneModel original) {
        super(original);
    }

    static void wrap(ModelEvent.ModifyBakingResult event) {
        event.getModels().replaceAll((id, model) -> id.id().getNamespace().equals(Samidare.MOD_ID)
                && id.id().getPath().startsWith("nameplate_") && !id.variant().equals("inventory")
                ? new NameplateMountModel(model) : model);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData incoming) {
        var base = super.getModelData(level, pos, state, incoming);
        float inset = (float) ((WritableSignBlock) state.getBlock()).mountInset(level, pos, state);
        return inset == 0 ? base : base.derive().with(INSET, inset).build();
    }

    @Override
    public List<SceneQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        var quads = super.getQuads(state, side, random, data, type);
        Float inset = data.get(INSET);
        if (inset == null || state == null || quads.isEmpty()) return quads;
        var back = state.getValue(HorizontalDirectionalBlock.FACING).getOpposite();
        return quads.stream().map(quad -> shifted.computeIfAbsent(new ShiftedQuad(quad, back, inset), key ->
                QuadTransformers.applying(new Transformation(new Vector3f(key.inset() * key.back().getStepX(), 0,
                        key.inset() * key.back().getStepZ()), null, null, null)).process(key.quad()))).toList();
    }
}
