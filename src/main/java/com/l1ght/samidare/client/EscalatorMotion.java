package com.l1ght.samidare.client;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.home.Escalator;
import com.l1ght.samidare.home.Escalator.Travel;
import com.l1ght.samidare.home.HomeBlock;
import com.l1ght.samidare.home.LinePorts;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Fixed glass, skirts and steel pans stay in terrain. Clip a common moving train of
 * treads at the two comb plates and across chunk boundaries, with no ticking block entities. */
@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class EscalatorMotion {
    private static volatile EscalatorMotion current = new EscalatorMotion();
    private final MovingCells cells = new MovingCells();
    private final Map<BlockPos, Span> spans = new HashMap<>();
    private int tick;
    private TextureAtlasSprite tread, steel, rubber;
    private EscalatorMotion() {}
    static void clear() { current = new EscalatorMotion(); }
    static void observe(BlockPos p) { current.cells.observe(p); }
    @SubscribeEvent public static void ride(PlayerTickEvent.Post event) {
        if (event.getEntity().isLocalPlayer()) Escalator.carry(event.getEntity());
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) clear();
    }
    @SubscribeEvent public static void drop(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ClientLevel world)) return;
        var index=current;
        if (index.cells.isEmpty()) return;
        var chunk=event.getChunk().getPos();
        index.cells.drop(world,chunk);
        index.spans.keySet().removeIf(p->chunk.x()==p.getX()>>4 && chunk.z()==p.getZ()>>4);
    }
    private static final class Span {
        final AABB bounds;
        int seen, light, turns, sign;
        boolean left, low, high;
        Span(BlockPos p) { bounds = new AABB(p).inflate(.35,.8,.35); }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        var index=current;
        if (mc.level==null || mc.isPaused() || index.cells.isEmpty() || (++index.tick & 1)!=0) return;
        index.update(mc,mc.level);
    }
    private static boolean continues(BlockState state,BlockState next) {
        var block=(HomeBlock)state.getBlock();
        return next.is(block) && next.getValue(FACING)==state.getValue(FACING)
                && block.colOf(state)==block.colOf(next) && next.getValue(Escalator.TRAVEL)==state.getValue(Escalator.TRAVEL);
    }
    private void update(Minecraft mc, ClientLevel world) {
        var eye=mc.gameRenderer.getMainCamera().position();
        for (var candidate : cells.nearest(eye,32,128)) {
            var p=candidate.pos();
            var s=world.getBlockState(p);
            if (!Escalator.RUN.equals(LinePorts.id(s)) || s.getValue(Escalator.TRAVEL)==Travel.STOPPED) {
                cells.forget(p);
                continue;
            }
            var f=s.getValue(FACING);
            var span=spans.computeIfAbsent(p,Span::new);
            span.seen=tick;
            span.sign=s.getValue(Escalator.TRAVEL).sign;
            span.light=LevelRenderer.getLightCoords(world,p.above());
            span.turns=f.get2DDataValue();
            span.left=((HomeBlock)s.getBlock()).colOf(s)==0;
            span.low=!continues(s,world.getBlockState(p.relative(f).below()));
            span.high=!continues(s,world.getBlockState(p.relative(f.getOpposite()).above()));
        }
        spans.values().removeIf(span->span.seen!=tick);
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent.AfterOpaqueFeatures event) {
        if (!current.spans.isEmpty())
            current.render(event);
    }
    private void render(RenderLevelStageEvent event) {
        var mc=Minecraft.getInstance();
        if (mc.level==null) return;
        if (tread==null) {
            var atlas=net.minecraft.client.Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.BLOCKS);
            tread=atlas.getSprite(Identifier.fromNamespaceAndPath(Samidare.MOD_ID,"block/district/tread_pair"));
            steel=atlas.getSprite(Identifier.fromNamespaceAndPath(Samidare.MOD_ID,"block/district/flint"));
            rubber=atlas.getSprite(Identifier.fromNamespaceAndPath(Samidare.MOD_ID,"block/district/inkblack"));
        }
        var eye=event.getLevelRenderState().cameraRenderState.pos;
        var poses=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        var layer=net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
        VertexConsumer out=null;
        float phase=(float)(((mc.level.getGameTime()&31L)+net.minecraft.client.Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false))*Escalator.SPEED);
        for (var e:spans.entrySet()) {
            var p=e.getKey(); var span=e.getValue();
            if (!event.getLevelRenderState().cameraRenderState.cullFrustum.isVisible(span.bounds)) continue;
            if (out==null) out=buffers.getBuffer(layer);
            poses.pushPose();
            poses.translate(p.getX()+.5-eye.x(),p.getY()-eye.y,p.getZ()+.5-eye.z());
            if (span.turns!=0) poses.mulPose(Axis.YP.rotationDegrees(-90*span.turns));
            poses.translate(-.5,0,-.5);
            drawSpan(out,poses.last(),span,span.sign==1?phase:1-phase);
            poses.popPose();
        }
        if (out!=null) buffers.endBatch(layer);
    }
    private static float height(Span span,float h) {
        if (span.low && h<.125f) return .125f;
        if (span.high && h>1.125f) return 1.125f;
        return h;
    }
    private void drawSpan(VertexConsumer out,PoseStack.Pose pose,Span span,float phase) {
        float left=span.left?.125f:0, right=left+.875f;
        int light=span.light;
        float offset=phase%.25f;
        for (int i=-1;i<4;i++) {
            float start=i*.25f+offset, end=start+.25f;
            float a=Math.max(0,start), b=Math.min(1,end);
            if (b-a<1e-6f) continue;
            float z=1-a, back=1-b, y=height(span,end);
            // Top and front sample the exact two islands of the authored 32x16 tread.
            // Trim UVs with the physical cut; never squeeze the last step into a slice.
            float u=(end-a)*2, v=(end-b)*2;
            point(out,pose,tread,light,left,y,z,0,u,0,1,0);
            point(out,pose,tread,light,right,y,z,.875f,u,0,1,0);
            point(out,pose,tread,light,right,y,back,.875f,v,0,1,0);
            point(out,pose,tread,light,left,y,back,0,v,0,1,0);
            if (start>=0 || span.low) {
                float bottom=height(span,Math.max(0,start));
                float row=.4375f+2*(y-bottom);
                point(out,pose,tread,light,left,bottom,z,0,row,0,0,1);
                point(out,pose,tread,light,right,bottom,z,.875f,row,0,0,1);
                point(out,pose,tread,light,right,y,z,.875f,.4375f,0,0,1);
                point(out,pose,tread,light,left,y,z,0,.4375f,0,0,1);
            }
            // Only the two cheeks behind glass. There is no face at the centre seam.
            float x=span.left?left:right, n=span.left?-1:1;
            float z1=span.left?z:back, z2=span.left?back:z;
            float lo1=1-z1-.03125f, lo2=1-z2-.03125f;
            point(out,pose,steel,light,x,y,z1,0,0,n,0,0);
            point(out,pose,steel,light,x,y,z2,b-a,0,n,0,0);
            point(out,pose,steel,light,x,lo2,z2,b-a,y-lo2,n,0,0);
            point(out,pose,steel,light,x,lo1,z1,0,y-lo1,n,0,0);
        }
        // A subtle vulcanised seam travels along the rubber at the same linear speed.
        float x=span.left?0:.875f;
        float z=1+6.5f/16f/(float)Math.sqrt(2)-phase;
        float y=1+11f/16f*(float)Math.sqrt(2)-z+.001f;
        float width=.022097f;
        point(out,pose,rubber,light,x,y,z,0,0,0,.7071f,.7071f);
        point(out,pose,rubber,light,x+.125f,y,z,.125f,0,0,.7071f,.7071f);
        point(out,pose,rubber,light,x+.125f,y+width,z-width,.125f,.03125f,0,.7071f,.7071f);
        point(out,pose,rubber,light,x,y+width,z-width,0,.03125f,0,.7071f,.7071f);
    }
    private static void point(VertexConsumer out,PoseStack.Pose pose,TextureAtlasSprite tex,int light,
            float x,float y,float z,float u,float v,float nx,float ny,float nz) {
        int shade=ny>.99f?255:ny>0?185:215;
        out.addVertex(pose,x,y,z).setColor(shade,shade,shade,255).setUv(tex.getU(u),tex.getV(v))
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,nx,ny,nz);
    }
}
