package com.l1ght.samidare.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;

/** Snapshot the original renderer's local vertices at extraction, never its live world/BE references. */
public final class Draw261 implements MultiBufferSource {
    private final List<Batch> batches = new ArrayList<>();
    @Override public VertexConsumer getBuffer(RenderType type) {
        if (!batches.isEmpty() && batches.getLast().type == type && type.canConsolidateConsecutiveGeometry())
            return batches.getLast();
        var batch = new Batch(type);
        batches.add(batch);
        return batch;
    }
    public void submit(PoseStack pose, SubmitNodeCollector collector) {
        for (var batch : batches) if (batch.used > 0)
            collector.submitCustomGeometry(pose, batch.type, batch::replay);
    }
    public static void gui(GuiGraphicsExtractor g, BiConsumer<PoseStack,MultiBufferSource> draw) {
        var local = new Draw261();
        draw.accept(new PoseStack(),local);
        local.extractGui(g);
    }
    public void extractGui(GuiGraphicsExtractor g) {
        var matrix = new Matrix3x2f(g.pose());
        var clip = g.peekScissorStack();
        for (var batch : batches) {
            if (batch.used == 0) continue;
            ScreenRectangle bounds = batch.bounds(matrix);
            if (clip != null) bounds = bounds.intersection(clip);
            if (bounds == null) continue;
            var texture = ((com.l1ght.samidare.city.mixin.DrawTypeAccess)batch.type).samidare$setup().getTextures().get("Sampler0");
            var setup = texture == null ? TextureSetup.noTexture() : TextureSetup.singleTexture(texture.textureView(),texture.sampler());
            var id = batch.type.pipeline().getLocation().getPath();
            var pipeline = texture == null ? RenderPipelines.GUI : id.contains("intensity") ? RenderPipelines.GUI_TEXT_INTENSITY
                    : id.contains("text/") || id.endsWith("text") ? RenderPipelines.GUI_TEXT : RenderPipelines.GUI_TEXTURED;
            g.submitGuiElementRenderState(new GuiBatch(batch,matrix,pipeline,setup,clip,bounds));
        }
    }
    private record GuiBatch(Batch data, Matrix3x2f matrix, RenderPipeline pipeline, TextureSetup textureSetup,
                            ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
        public void buildVertices(VertexConsumer out) {
            for (int i=0;i<data.used;i+=Batch.STEP) {
                var v=data.v;
                var p=out.addVertexWith2DPose(matrix,v[i],v[i+1]);
                if (textureSetup.texure0()!=null) p.setUv(v[i+4],v[i+5]);
                p.setColor((data.flags(i)&1)!=0?data.bits(i+3):-1);
            }
        }
    }
    // Flat primitive storage: no per-vertex closures or mutable entity accesses on the submit thread.
    private static final class Batch implements VertexConsumer {
        static final int STEP=13;
        final RenderType type;
        int used;
        float[] v=new float[STEP*8];
        Batch(RenderType type){this.type=type;}
        int bits(int n){return Float.floatToRawIntBits(v[n]);}
        int flags(int i){return (int)v[i+12];}
        Batch mark(int mask){int i=used-STEP;v[i+12]=flags(i)|mask;return this;}
        public Batch addVertex(float x,float y,float z){
            if(used==v.length)v=Arrays.copyOf(v,v.length*2);
            v[used]=x;v[used+1]=y;v[used+2]=z;used+=STEP;return this;
        }
        public Batch setColor(int r,int g,int b,int a){return setColor((a&255)<<24|(r&255)<<16|(g&255)<<8|(b&255));}
        public Batch setColor(int color){v[used-STEP+3]=Float.intBitsToFloat(color);return mark(1);}
        public Batch setUv(float u,float w){v[used-STEP+4]=u;v[used-STEP+5]=w;return mark(2);}
        public Batch setUv1(int u,int w){v[used-STEP+6]=Float.intBitsToFloat((u&65535)|(w<<16));return mark(4);}
        public Batch setUv2(int u,int w){v[used-STEP+7]=Float.intBitsToFloat((u&65535)|(w<<16));return mark(8);}
        public Batch setNormal(float x,float y,float z){int i=used-STEP;v[i+8]=x;v[i+9]=y;v[i+10]=z;return mark(16);}
        public Batch setLineWidth(float w){v[used-STEP+11]=w;return mark(32);}
        void replay(PoseStack.Pose pose,VertexConsumer out){
            for(int i=0;i<used;i+=STEP){
                int mask=flags(i);var p=out.addVertex(pose,v[i],v[i+1],v[i+2]);
                if((mask&1)!=0)p.setColor(bits(i+3));
                if((mask&2)!=0)p.setUv(v[i+4],v[i+5]);
                if((mask&4)!=0)p.setOverlay(bits(i+6));
                if((mask&8)!=0)p.setLight(bits(i+7));
                if((mask&16)!=0)p.setNormal(pose,v[i+8],v[i+9],v[i+10]);
                if((mask&32)!=0)p.setLineWidth(v[i+11]);
            }
        }
        ScreenRectangle bounds(Matrix3x2f m){
            double l=Double.POSITIVE_INFINITY,t=l,r=-l,b=-l;
            for(int i=0;i<used;i+=STEP){
                double x=m.m00()*v[i]+m.m10()*v[i+1]+m.m20(),y=m.m01()*v[i]+m.m11()*v[i+1]+m.m21();
                l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y);
            }
            int x=(int)Math.floor(l),y=(int)Math.floor(t);
            return new ScreenRectangle(x,y,Math.max(1,(int)Math.ceil(r)-x),Math.max(1,(int)Math.ceil(b)-y));
        }
    }
}
