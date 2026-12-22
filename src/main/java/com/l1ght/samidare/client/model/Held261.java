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
        var passes=model instanceof LayeredModel m?m.getRenderPasses(stack,false):java.util.List.of(model);
        for(var pass:passes){
            var layer=state.newLayer();
            layer.setUsesBlockLight(pass.usesBlockLight());
            layer.setItemTransform(pass.getTransforms().getTransform(context));
            layer.setParticleMaterial(new Material.Baked(pass.getParticleIcon(),false));
            if(stack.hasFoil())layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
            var faces=layer.prepareQuadList();
            var types=pass instanceof LayeredModel m?m.getRenderTypes(stack,false):java.util.List.<net.minecraft.client.renderer.rendertype.RenderType>of();
            var type=types.size()==1?types.getFirst():null;
            var random=RandomSource.create(42);
            for(int i=0;i<7;i++) {
                random.setSeed(42);
                for(var q:LayeredModel.quads(pass,null,i==6?null:Direction.from3DDataValue(i),random,ModelData.EMPTY,type)){
                    var baked=q.bake(type);faces.add(baked);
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
