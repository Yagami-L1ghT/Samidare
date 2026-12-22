package com.l1ght.samidare.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import static com.l1ght.samidare.client.model.IQuadTransformer.*;

/** Emit the author's packed vertex data without round-tripping through flat vanilla face normals. */
public final class Mesh261 {
    private static float f(int n){return Float.intBitsToFloat(n);}
    public static void render(PoseStack.Pose pose,VertexConsumer out,BlockState state,SceneModel model,
                              float r,float g,float b,int light,int overlay){
        var rand=RandomSource.create(42);
        for(int side=0;side<=6;side++){
            rand.setSeed(42);
            for(var q:model.getQuads(state,side==6?null:Direction.from3DDataValue(side),rand))
                quad(pose,out,q,q.isTinted()?r:1,q.isTinted()?g:1,q.isTinted()?b:1,1,light,overlay);
        }
    }
    public static void quad(PoseStack.Pose pose,VertexConsumer out,SceneQuad q,float r,float g,float b,float a,int light,int overlay){
        var v=q.getVertices();var normal=q.getDirection().getUnitVec3f();
        for(int i=0;i<v.length;i+=STRIDE){
            int c=v[i+COLOR],n=v[i+NORMAL],emission=v[i+UV2];
            int lit=Math.max(light&65535,emission&65535)|(Math.max(light>>>16,emission>>>16)<<16);
            var p=out.addVertex(pose,f(v[i]),f(v[i+1]),f(v[i+2]))
                .setColor((int)((c&255)*r),(int)(((c>>>8)&255)*g),(int)(((c>>>16)&255)*b),(int)((c>>>24)*a))
                .setUv(f(v[i+UV0]),f(v[i+UV0+1])).setOverlay(overlay).setLight(lit);
            if((n&0xffffff)==0)p.setNormal(pose,normal);
            else p.setNormal(pose,((byte)n)/127f,((byte)(n>>8))/127f,((byte)(n>>16))/127f);
        }
    }
}
