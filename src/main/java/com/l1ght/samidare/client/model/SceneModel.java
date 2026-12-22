package com.l1ght.samidare.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.model.data.ModelData;

/** Samidare's state-aware scene operators. The native terrain, BER and item boundaries
 * use 26.1 BlockStateModel, SubmitNodeCollector and ItemModel, respectively. */
public interface SceneModel {
    List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random);
    List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer);
    ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData input);
    SceneLayers getRenderTypes(BlockState state, RandomSource random, ModelData data);
    default List<RenderType> getRenderTypes(ItemStack stack,boolean fabulous) {
        return getRenderTypes(null,RandomSource.create(42),ModelData.EMPTY).stream().map(layer -> Mesh261.entity(layer,fabulous)).toList();
    }
    default List<SceneModel> getRenderPasses(ItemStack stack,boolean fabulous) { return List.of(this); }
    TextureAtlasSprite getParticleIcon();
    boolean useAmbientOcclusion();
    boolean isGui3d();
    boolean usesBlockLight();
    boolean isCustomRenderer();
    ItemTransforms getTransforms();
    ItemOverrides getOverrides();
    default SceneModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean left) {
        getTransforms().getTransform(context).apply(left,pose.last());
        return this;
    }
}
