package com.l1ght.samidare.client.model;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.model.data.ModelData;

public final class Mesh261 {
    /** Match 26.1's block-atlas item passes, independently of the terrain layer. */
    public static void material(net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer baker,
                                net.minecraft.client.renderer.texture.TextureAtlasSprite sprite, int layer) {
        var terrain = switch (layer) {
            case 0 -> ChunkSectionLayer.SOLID;
            case 1 -> ChunkSectionLayer.CUTOUT;
            case 2 -> ChunkSectionLayer.TRANSLUCENT;
            default -> throw new IllegalArgumentException("Invalid Samidare material layer: " + layer);
        };
        baker.setSprite(sprite, terrain, terrain.translucent()
            ? net.minecraft.client.renderer.Sheets.translucentBlockItemSheet()
            : net.minecraft.client.renderer.Sheets.cutoutBlockItemSheet());
    }
    public static RenderType pass(ChunkSectionLayer layer) {
        return switch(layer) {
            case SOLID -> RenderTypes.solidMovingBlock();
            case CUTOUT -> RenderTypes.cutoutMovingBlock();
            case TRANSLUCENT -> RenderTypes.translucentMovingBlock();
        };
    }
    public static RenderType entity(RenderType type,boolean fabulous) {
        var id=TextureAtlas.LOCATION_BLOCKS;
        if(type==RenderTypes.solidMovingBlock()) return RenderTypes.entitySolid(id);
        if(type==RenderTypes.cutoutMovingBlock()) return RenderTypes.entityCutout(id);
        if(type==RenderTypes.translucentMovingBlock()) return fabulous ? RenderTypes.entityTranslucentCullItemTarget(id) : RenderTypes.entityTranslucent(id);
        return type;
    }
    public static void render(PoseStack.Pose pose,VertexConsumer out,BlockState state,SceneModel model,
                              float r,float g,float b,int light,int overlay) {
        render(pose,out,state,model,r,g,b,light,overlay,ModelData.EMPTY,null);
    }
    public static void render(PoseStack.Pose pose,VertexConsumer out,BlockState state,SceneModel model,
                              float r,float g,float b,int light,int overlay,ModelData data,RenderType type){
        var rand=RandomSource.create(42);
        for(int side=0;side<=6;side++){
            rand.setSeed(42);
            for(var q:model.getQuads(state,side==6?null:Direction.from3DDataValue(side),rand,data,type)) {
                boolean tint=q.materialInfo().tintIndex()>=0;
                quad(pose,out,q,tint?r:1,tint?g:1,tint?b:1,1,light,overlay);
            }
        }
    }
    public static void quad(PoseStack.Pose pose,VertexConsumer out,BakedQuad q,float r,float g,float b,float a,int light,int overlay){
        var normal=q.direction().getUnitVec3f();
        for(int i=0;i<4;i++){
            var pos=q.position(i);
            int c=q.bakedColors().color(i),n=q.bakedNormals().normal(i),emission=q.materialInfo().lightEmission()<<4;
            int lit=Math.max(light&65535,emission)|(Math.max(light>>>16,emission)<<16);
            var p=out.addVertex(pose,pos.x(),pos.y(),pos.z())
                .setColor((int)((c&255)*r),(int)(((c>>>8)&255)*g),(int)(((c>>>16)&255)*b),(int)((c>>>24)*a))
                .setUv(net.minecraft.client.model.geom.builders.UVPair.unpackU(q.packedUV(i)),net.minecraft.client.model.geom.builders.UVPair.unpackV(q.packedUV(i))).setOverlay(overlay).setLight(lit);
            if((n&0xffffff)==0)p.setNormal(pose,normal);
            else p.setNormal(pose,((byte)n)/127f,((byte)(n>>8))/127f,((byte)(n>>16))/127f);
        }
    }
}
