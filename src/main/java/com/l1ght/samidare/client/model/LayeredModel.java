package com.l1ght.samidare.client.model;

import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.l1ght.samidare.client.model.SceneQuad;
import com.l1ght.samidare.client.model.SceneModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Share a single mesh implementation between terrain, the terminal preview and dynamic renderers. */
public interface LayeredModel extends SceneModel {
    default ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) { return data; }
    default ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return ChunkRenderTypeSet.of(state == null ? net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock() : SceneQuad.type(net.minecraft.client.renderer.chunk.ChunkSectionLayer.byTransparency(SceneBake261.block(state).getParticleIcon().transparency())));
    }
    default List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) { return List.of(); }
    default List<SceneModel> getRenderPasses(ItemStack stack, boolean fabulous) { return List.of(this); }
    List<SceneQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer);

    static ModelData data(SceneModel model, BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return model instanceof LayeredModel m ? m.getModelData(level, pos, state, data) : data;
    }
    static ChunkRenderTypeSet layers(SceneModel model, BlockState state, RandomSource random, ModelData data) {
        return model instanceof LayeredModel m ? m.getRenderTypes(state, random, data)
                : ChunkRenderTypeSet.of(state == null ? net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock() : SceneQuad.type(net.minecraft.client.renderer.chunk.ChunkSectionLayer.byTransparency(SceneBake261.block(state).getParticleIcon().transparency())));
    }
    static List<SceneQuad> quads(SceneModel model, BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
        return model instanceof LayeredModel m ? m.getQuads(state, side, random, data, layer) : model.getQuads(state, side, random);
    }
    static SceneModel pass(SceneModel model, ModelData data, RenderType layer) {
        if (!(model instanceof LayeredModel)) return model;
        return new BakedModelWrapper<>(model) {
            @Override public List<SceneQuad> getQuads(BlockState state, Direction side, RandomSource random) {
                return quads(model, state, side, random, data, layer);
            }
        };
    }
}
