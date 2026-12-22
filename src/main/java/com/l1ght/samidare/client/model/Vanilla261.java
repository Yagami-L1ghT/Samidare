package com.l1ght.samidare.client.model;

import java.util.*;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.*;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** Retain vanilla variant selection, multipart predicates, and each part's own atlas and layer. */
public record Vanilla261(BlockStateModel model,ItemTransforms getTransforms,boolean usesBlockLight) implements LayeredModel {
    public static SceneModel wrap(BlockStateModel model){
        return model instanceof Terrain261 terrain ? terrain.model() : new Vanilla261(model,ItemTransforms.NO_TRANSFORMS,true);
    }
    public boolean isGui3d(){return true;}
    public boolean isCustomRenderer(){return false;}
    public boolean useAmbientOcclusion(){return parts(RandomSource.create(42)).stream().allMatch(BlockStateModelPart::useAmbientOcclusion);}
    public TextureAtlasSprite getParticleIcon(){return model.particleMaterial().sprite();}
    public ItemOverrides getOverrides(){return ItemOverrides.EMPTY;}
    private List<BlockStateModelPart> parts(RandomSource r){var list=new ArrayList<BlockStateModelPart>();model.collectParts(r,list);return list;}
    @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state,ModelData incoming){
        for(var part:parts(RandomSource.create(state.getSeed(pos)))) if(part instanceof Terrain261.Part custom)
            incoming=LayeredModel.data(custom.model(),level,pos,state,incoming);
        return incoming;
    }
    @Override public ChunkRenderTypeSet getRenderTypes(BlockState state,RandomSource r,ModelData data){
        Set<RenderType> types=new LinkedHashSet<>();
        for(var part:parts(r)) {
            if(part instanceof Terrain261.Part p) types.addAll(LayeredModel.layers(p.model(),state,r,data).layers());
            else for(int i=0;i<7;i++) for(var face:part.getQuads(i==6?null:Direction.from3DDataValue(i)))
                types.add(SceneQuad.type(face.materialInfo().layer()));
        }
        return ChunkRenderTypeSet.of(types);
    }
    @Override public List<SceneQuad> getQuads(BlockState state,Direction side,RandomSource r){return getQuads(state,side,r,ModelData.EMPTY,null);}
    @Override public List<SceneQuad> getQuads(BlockState state,Direction side,RandomSource r,ModelData data,RenderType layer){
        var out=new ArrayList<SceneQuad>();
        for(var part:parts(r)) {
            if(part instanceof Terrain261.Part p)out.addAll(LayeredModel.quads(p.model(),state,side,r,data,layer));
            else for(var face:part.getQuads(side))if(layer==null || face.materialInfo().layer()==SceneQuad.layer(layer))out.add(SceneQuad.read(face));
        }
        return out;
    }
}
