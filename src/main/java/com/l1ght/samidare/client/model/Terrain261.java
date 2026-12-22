package com.l1ght.samidare.client.model;

import java.util.*;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.*;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.model.data.ModelData;

/** NeoForge supplies the render region here. Never publish a key shared between
 * positions when adjoining walls, block entity state or LOD can change the mesh. */
public record Terrain261(SceneModel model,BlockState owner,int materialFlags) implements DynamicBlockStateModel {
    @Override public Material.Baked particleMaterial(){return new Material.Baked(model.getParticleIcon(),false);}
    @Override public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos,BlockState state,RandomSource random){return null;}
    @Override public void collectParts(RandomSource random,List<BlockStateModelPart> out){
        collect(owner,ModelData.EMPTY,random,out);
    }
    @Override public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,List<BlockStateModelPart> out){
        if(level==BlockAndTintGetter.EMPTY){collectParts(random,out);return;}
        collect(state,model.getModelData(level,pos,state,level.getModelData(pos)),random,out);
    }
    private void collect(BlockState state,ModelData data,RandomSource random,List<BlockStateModelPart> out){
        long seed=random.nextLong();
        var layers=model.getRenderTypes(state,RandomSource.create(seed),data);
        for(var layer:layers){
            List<List<BakedQuad>> faces=new ArrayList<>(7);
            int flags=0;boolean any=false;
            for(int i=0;i<7;i++){
                var side=i==6?null:Direction.from3DDataValue(i);
                var batch=model.getQuads(state,side,RandomSource.create(seed),data,layer);
                for(var q:batch) flags|=q.materialInfo().flags();
                faces.add(List.copyOf(batch));any|=!batch.isEmpty();
            }
            if(any)out.add(new Part(List.copyOf(faces),model.useAmbientOcclusion(),particleMaterial(),flags));
        }
    }
    record Part(List<List<BakedQuad>> faces,boolean useAmbientOcclusion,Material.Baked particleMaterial,int materialFlags) implements BlockStateModelPart {
        @Override public List<BakedQuad> getQuads(Direction side){return faces.get(side==null?6:side.get3DDataValue());}
    }
}
