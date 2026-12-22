package com.l1ght.samidare.client.model;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.*;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import org.joml.Vector3fc;

/** 26.1 item extraction, including street kit recipe overrides and multilayer held fixtures. */
public record Held261(SceneModel base) implements ItemModel {
    @Override public void update(ItemStackRenderState state,ItemStack stack,ItemModelResolver resolver,ItemDisplayContext context,
                                 ClientLevel level,ItemOwner owner,int seed){
        var model=base.getOverrides().resolve(base,stack,level,owner instanceof LivingEntity e?e:null,seed);
        state.appendModelIdentityElement(model);
        var passes=model.getRenderPasses(stack,false);
        for(var pass:passes){
            var layer=state.newLayer();
            layer.setUsesBlockLight(pass.usesBlockLight());
            layer.setItemTransform(pass.getTransforms().getTransform(context));
            layer.setParticleMaterial(new Material.Baked(pass.getParticleIcon(),false));
            if(stack.hasFoil())layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
            var faces=layer.prepareQuadList();
            var types=pass.getRenderTypes(stack,false);
            var type=types.size()==1?types.getFirst():null;
            var random=RandomSource.create(42);
            for(int i=0;i<7;i++) {
                random.setSeed(42);
                for(var q:pass.getQuads(null,i==6?null:Direction.from3DDataValue(i),random)){
                    var baked=q;
                    if (type!=null && type!=q.materialInfo().itemRenderType()) {
                        var m=q.materialInfo();
                        var material=new net.minecraft.client.resources.model.geometry.BakedQuad.MaterialInfo(m.sprite(),m.layer(),type,m.tintIndex(),m.shade(),m.lightEmission(),m.ambientOcclusion());
                        baked=new net.minecraft.client.resources.model.geometry.BakedQuad(q.position(0),q.position(1),q.position(2),q.position(3),q.packedUV(0),q.packedUV(1),q.packedUV(2),q.packedUV(3),q.direction(),material,q.bakedNormals(),q.bakedColors());
                    }
                    faces.add(baked);
                    if((baked.materialInfo().flags()&net.minecraft.client.resources.model.geometry.BakedQuad.FLAG_ANIMATED)!=0)state.setAnimated();
                }
            }
            layer.setExtents(()->{
                var vertices=new Vector3fc[4*faces.size()];int i=0;
                for(var q:faces)for(int j=0;j<4;j++)vertices[i++]=q.position(j);
                return vertices;
            });
        }
    }
}
