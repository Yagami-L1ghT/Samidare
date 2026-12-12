package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.board.WritableSignBlock;
import com.mojang.math.Transformation;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.joml.Vector3f;

final class NameplateMountModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Float> INSET = new ModelProperty<>();
    private final Map<ShiftedQuad, BakedQuad> shifted = new ConcurrentHashMap<>();
    private record ShiftedQuad(BakedQuad quad, Direction back, float inset) {}

    private NameplateMountModel(BakedModel original) {
        super(original);
    }

    static void wrap(ModelEvent.ModifyBakingResult event) {
        event.getModels().replaceAll((id, model) -> id.getNamespace().equals(Samidare.MOD_ID)
                && id.getPath().startsWith("nameplate_") && !(id instanceof net.minecraft.client.resources.model.ModelResourceLocation location && location.getVariant().equals("inventory"))
                ? new NameplateMountModel(model) : model);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData incoming) {
        var base = super.getModelData(level, pos, state, incoming);
        float inset = (float) ((WritableSignBlock) state.getBlock()).mountInset(level, pos, state);
        return inset == 0 ? base : base.derive().with(INSET, inset).build();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        var quads = super.getQuads(state, side, random, data, type);
        Float inset = data.get(INSET);
        if (inset == null || state == null || quads.isEmpty()) return quads;
        var back = state.getValue(HorizontalDirectionalBlock.FACING).getOpposite();
        return quads.stream().map(quad -> shifted.computeIfAbsent(new ShiftedQuad(quad, back, inset), key ->
                QuadTransformers.applying(new Transformation(new Vector3f(key.inset() * key.back().getStepX(), 0,
                        key.inset() * key.back().getStepZ()), null, null, null)).process(key.quad()))).toList();
    }
}
