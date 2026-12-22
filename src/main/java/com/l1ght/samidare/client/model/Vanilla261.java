package com.l1ght.samidare.client.model;

import java.util.*;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.*;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.model.data.ModelData;

/** Vanilla weighted and multipart selection is sampled once per block, not once per face. */
public record Vanilla261(BlockStateModel model,ItemTransforms getTransforms,boolean usesBlockLight) implements SceneModel {
    private static final net.neoforged.neoforge.model.data.ModelProperty<List<BlockStateModelPart>> SELECTED = new net.neoforged.neoforge.model.data.ModelProperty<>();
    static SceneModel wrap(BlockStateModel model){
        return model instanceof Terrain261 terrain ? terrain.model() : new Vanilla261(model,ItemTransforms.NO_TRANSFORMS,true);
    }
    public boolean isGui3d(){return true;}
    public boolean isCustomRenderer(){return false;}
    public boolean useAmbientOcclusion(){return parts(RandomSource.create(42),ModelData.EMPTY).stream().allMatch(BlockStateModelPart::useAmbientOcclusion);}
    public TextureAtlasSprite getParticleIcon(){return model.particleMaterial().sprite();}
    public ItemOverrides getOverrides(){return ItemOverrides.EMPTY;}
    private List<BlockStateModelPart> parts(RandomSource r,ModelData data){
        var selected=data.get(SELECTED); if(selected!=null)return selected;
        var list=new ArrayList<BlockStateModelPart>();model.collectParts(r,list);return list;
    }
    @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state,ModelData incoming){
        var list = new ArrayList<BlockStateModelPart>();
        model.collectParts(level,pos,state,RandomSource.create(state.getSeed(pos)),list);
        for(var part:list){var scene=SceneSource.lookup(part);if(scene!=null) incoming=scene.getModelData(level,pos,state,incoming);}
        return incoming.derive().with(SELECTED,List.copyOf(list)).build();
    }
    @Override public SceneLayers getRenderTypes(BlockState state,RandomSource r,ModelData data){
        Set<RenderType> types=new LinkedHashSet<>();
        for(var part:parts(r,data)) {
            var scene=SceneSource.lookup(part);
            if(scene!=null) types.addAll(scene.getRenderTypes(state,r,data));
            else for(int i=0;i<7;i++) for(var face:part.getQuads(i==6?null:Direction.from3DDataValue(i)))
                types.add(Mesh261.pass(face.materialInfo().layer()));
        }
        return SceneLayers.of(types);
    }
    @Override public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource r){return getQuads(state,side,r,ModelData.EMPTY,null);}
    @Override public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource r,ModelData data,RenderType layer){
        var out=new ArrayList<BakedQuad>();
        for(var part:parts(r,data)) {
            var scene=SceneSource.lookup(part);
            if(scene!=null)out.addAll(scene.getQuads(state,side,r,data,layer));
            else for(var face:part.getQuads(side))if(layer==null || Mesh261.pass(face.materialInfo().layer())==layer)out.add(face);
        }
        return out;
    }
}
