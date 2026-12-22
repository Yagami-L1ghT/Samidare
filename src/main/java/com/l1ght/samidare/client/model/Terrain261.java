package com.l1ght.samidare.client.model;

import com.l1ght.samidare.client.ShinkansenLighting;
import java.util.*;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.model.FabricBlockStateModel;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.*;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import java.util.function.Predicate;
import static com.l1ght.samidare.client.model.IQuadTransformer.*;

/** Adapter for 26.1 terrain: preserve the original per-layer model-data query and FRAPI face culling. */
public record Terrain261(SceneModel model, BlockState state, int materialFlags) implements BlockStateModel, FabricBlockStateModel {
    @Override public Material.Baked particleMaterial(){return new Material.Baked(model.getParticleIcon(), false);}
    @Override public void collectParts(RandomSource random,List<BlockStateModelPart> out){out.add(new Part(model,state,random,materialFlags));}
    @Override public Object createGeometryKey(BlockAndTintGetter level,BlockPos pos,BlockState state, RandomSource random){
        // Neighbour skins, switch states and tabletop inserts cannot be cached by block state alone.
        return null;
    }
    @Override public void emitQuads(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state,
                                    RandomSource random, Predicate<Direction> culled){
        boolean train=com.l1ght.samidare.client.ShinkansenLighting.enabled(state.getBlock());
        var data=LayeredModel.data(model,level,pos,state,ModelData.EMPTY);
        long seed=random.nextLong();
        for(var layer: LayeredModel.layers(model,state,random,data)){
            for(int face=0;face<=6;face++){
                var side=face==6?null:Direction.from3DDataValue(face);
                if(side!=null && culled.test(side))continue;
                random.setSeed(seed);
                for(var q:LayeredModel.quads(model,state,side,random,data,layer)){
                    var v=q.getVertices();
                    out.fromBakedQuad(q.bake(layer)).cullFace(side)
                       .ambientOcclusion(model.useAmbientOcclusion()&&MeshQuad.ambient(q)?TriState.DEFAULT:TriState.FALSE);
                    int tint=train && q.isTinted()?com.l1ght.samidare.client.ShinkansenLighting.shade(state,level,q.getTintIndex()):-1;
                    if(train)out.tintIndex(-1);
                    for(int i=0;i<4;i++){
                        int offset=i*STRIDE,c=v[offset+COLOR],n=v[offset+NORMAL];
                        out.color(i,net.minecraft.util.ARGB.multiply(tint,(c & 0xff00ff00)|((c & 255)<<16)|((c>>>16)&255))).lightmap(i,v[offset+UV2]);
                        if((n&0xffffff)!=0)out.normal(i,((byte)n)/127f,((byte)(n>>8))/127f,((byte)(n>>16))/127f);
                    }
                    out.emit();
                }
            }
        }
    }
    public record Part(SceneModel model,BlockState state,long seed,int materialFlags) implements BlockStateModelPart {
        public Part(SceneModel model,BlockState state,RandomSource random,int flags){this(model,state,random.nextLong(),flags);}
        public boolean useAmbientOcclusion(){return model.useAmbientOcclusion();}
        public Material.Baked particleMaterial(){return new Material.Baked(model.getParticleIcon(),false);}
        public List<BakedQuad> getQuads(Direction side){
            var random=RandomSource.create(seed);var result=new ArrayList<BakedQuad>();
            for(RenderType layer:LayeredModel.layers(model,state,random,ModelData.EMPTY)){
                random.setSeed(seed);
                for(var q:LayeredModel.quads(model,state,side,random,ModelData.EMPTY,layer))result.add(q.bake(layer));
            }
            return result;
        }
    }
}
