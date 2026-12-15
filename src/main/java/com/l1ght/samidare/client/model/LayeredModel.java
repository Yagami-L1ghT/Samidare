package com.l1ght.samidare.client.model;

import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Share a single mesh implementation between terrain, the terminal preview and dynamic renderers. */
public interface LayeredModel extends BakedModel {
    default ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) { return data; }
    default ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return ChunkRenderTypeSet.of(state == null ? RenderType.solid() : ItemBlockRenderTypes.getChunkRenderType(state));
    }
    default List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) { return List.of(); }
    default List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) { return List.of(this); }
    List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer);

    @Override default boolean isVanillaAdapter() { return false; }
    @Override default void emitBlockQuads(BlockAndTintGetter level, BlockState state, BlockPos pos,
                                          Supplier<RandomSource> random, RenderContext context) {
        ModelData data = getModelData(level, pos, state, ModelData.EMPTY);
        for (var layer : getRenderTypes(state, random.get(), data)) {
            emitLayer(state, data, layer, random, context);
        }
    }
    @Override default void emitItemQuads(ItemStack stack, Supplier<RandomSource> random, RenderContext context) {
        for (var pass : getRenderPasses(stack,false)) {
            if (!(pass instanceof LayeredModel model)) continue;
            var types = model.getRenderTypes(stack,false);
            if (types.size()==1) model.emitLayer(null, ModelData.EMPTY, types.get(0),random,context);
            else model.emitLayer(null,ModelData.EMPTY,null,random,context);
        }
    }
    private void emitLayer(BlockState state, ModelData data, RenderType layer, Supplier<RandomSource> random, RenderContext context) {
        var renderer = RendererAccess.INSTANCE.getRenderer();
        var emitter = context.getEmitter();
        var finder = renderer.materialFinder().blendMode(layer == null ? BlendMode.DEFAULT :
            layer==net.minecraft.client.renderer.Sheets.translucentItemSheet() ? BlendMode.TRANSLUCENT :
            layer==net.minecraft.client.renderer.Sheets.cutoutBlockSheet() ? BlendMode.CUTOUT :
            layer==net.minecraft.client.renderer.Sheets.solidBlockSheet() ? BlendMode.SOLID : BlendMode.fromRenderLayer(layer));
        var shaded = finder.ambientOcclusion(useAmbientOcclusion() ? TriState.DEFAULT : TriState.FALSE).find();
        var flat = finder.ambientOcclusion(TriState.FALSE).find();
        for (int face = 0; face <= 6; ++face) {
            Direction side = face == 6 ? null : Direction.from3DDataValue(face);
            if (side != null && state != null && context.isFaceCulled(side)) continue;
            for (var quad : getQuads(state, side, random.get(), data, layer)) {
                var material = quad instanceof MeshQuad mesh && !mesh.ambient() ? flat : shaded;
                emitter.fromVanilla(quad, material, side).emit();
            }
        }
    }
    static ModelData data(BakedModel model, BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return model instanceof LayeredModel m ? m.getModelData(level, pos, state, data) : data;
    }
    static ChunkRenderTypeSet layers(BakedModel model, BlockState state, RandomSource random, ModelData data) {
        return model instanceof LayeredModel m ? m.getRenderTypes(state, random, data)
                : ChunkRenderTypeSet.of(state == null ? RenderType.solid() : ItemBlockRenderTypes.getChunkRenderType(state));
    }
    static List<BakedQuad> quads(BakedModel model, BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
        return model instanceof LayeredModel m ? m.getQuads(state, side, random, data, layer) : model.getQuads(state, side, random);
    }
    static BakedModel pass(BakedModel model, ModelData data, RenderType layer) {
        if (!(model instanceof LayeredModel)) return model;
        return new BakedModelWrapper<>(model) {
            @Override public boolean isVanillaAdapter() { return true; }
            @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
                return quads(model, state, side, random, data, layer);
            }
        };
    }
}
