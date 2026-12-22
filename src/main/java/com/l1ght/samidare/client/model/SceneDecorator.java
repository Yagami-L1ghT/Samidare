package com.l1ght.samidare.client.model;

import java.util.List;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.model.data.ModelData;

public class SceneDecorator<T extends SceneModel> implements SceneModel {
    protected final T originalModel;
    protected SceneDecorator(T model) { originalModel=java.util.Objects.requireNonNull(model); }
    public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource random){return originalModel.getQuads(state,side,random);}
    public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource random,ModelData data,RenderType type){return originalModel.getQuads(state,side,random,data,type);}
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state,ModelData data){return originalModel.getModelData(level,pos,state,data);}
    public SceneLayers getRenderTypes(BlockState state,RandomSource random,ModelData data){return originalModel.getRenderTypes(state,random,data);}
    public TextureAtlasSprite getParticleIcon(){return originalModel.getParticleIcon();}
    public boolean useAmbientOcclusion(){return originalModel.useAmbientOcclusion();}
    public boolean isGui3d(){return originalModel.isGui3d();}
    public boolean usesBlockLight(){return originalModel.usesBlockLight();}
    public boolean isCustomRenderer(){return originalModel.isCustomRenderer();}
    public ItemTransforms getTransforms(){return originalModel.getTransforms();}
    public ItemOverrides getOverrides(){return originalModel.getOverrides();}
}
