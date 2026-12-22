package com.l1ght.samidare.client;

import com.l1ght.samidare.client.model.*;
import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.home.HomeBlock;
import com.l1ght.samidare.home.LinePorts;
import com.l1ght.samidare.home.RollerCargo;
import com.l1ght.samidare.home.RollerCargo.Step;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.l1ght.samidare.client.model.SceneQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static com.l1ght.samidare.client.model.IQuadTransformer.*;

/** A moving wear pattern on the steel, not another renderer for the conveyor.
 * The static, fully detailed roller stays in terrain for distance and fallback. */
public final class RollerMotion {
    private static final int RANGE = 16, MAX_CELLS = 48;
    private static volatile RollerMotion current = new RollerMotion();
    private final MovingCells sections = new MovingCells();
    private final Map<BlockPos, Run> active = new HashMap<>();
    private final Map<Shape, List<Drum>> shapes = new HashMap<>();
    private final Map<BlockPos, Step> sampled = new HashMap<>();
    private int tick;

    private RollerMotion() {}
    static void clear() { current = new RollerMotion(); }
    static void observe(BlockPos p) {
        current.sections.observe(p);
    }
    static void drop(ClientLevel level, net.minecraft.world.level.chunk.LevelChunk removed) {
        var index = current;
        if (index.sections.isEmpty()) return;
        var chunk = removed.getPos();
        index.sections.drop(level,chunk);
        index.active.keySet().removeIf(p -> chunk.x() == p.getX() >> 4 && chunk.z() == p.getZ() >> 4);
    }

    private record Shape(BlockState state, int ports, int ends) {}
    private static final class Run {
        final AABB bounds;
        List<Drum> drums;
        int light, updated;
        float phase, rate;
        Run(BlockPos p) { bounds = new AABB(p); }
    }
    public static void tick() {
        var mc = Minecraft.getInstance();
        if (RollerCargo.drive == null || mc.level == null || mc.isPaused() || current.sections.isEmpty()) return;
        current.update(mc, mc.level, mc.gameRenderer.getMainCamera().position());
    }
    private void update(Minecraft mc, ClientLevel world, Vec3 eye) {
        for (var run : active.values()) run.phase = (run.phase + run.rate) % 1f;
        // Sample power every two ticks. The closest cells win, including at a section boundary.
        if ((++tick & 1) != 0) return;
        var near = sections.nearest(eye,RANGE,MAX_CELLS);
        sampled.clear();
        for (var candidate : near) {
            var p = candidate.pos();
            var s = world.getBlockState(p);
            if (!LinePorts.ROLLER.equals(LinePorts.id(s)) || ((HomeBlock)s.getBlock()).mode(s)!=1) {
                sections.forget(p);
                continue;
            }
            if (!sampled.containsKey(p)) RollerCargo.drive.trace(world,p,sampled);
            var step = sampled.get(p);
            if (step == null) continue;
            int a = LinePorts.bit(step.from()), b = LinePorts.bit(step.to());
            var key = new Shape(s,a | b,(step.first()?a:0) | (step.last()?b:0));
            var drums = shapes.computeIfAbsent(key, k -> readDrums(mc,world,p,k));
            if (drums.isEmpty()) continue;
            var run = active.computeIfAbsent(p, Run::new);
            run.drums = drums;
            run.light = LevelRenderer.getLightCoords(world,p.above());
            run.updated = tick;
            // Canonical orientation keeps accumulated displacement continuous on reversal.
            run.rate = (a < b ? 1 : -1) * step.speed() * 16f / (1.5f * (float)Math.PI);
        }
        active.values().removeIf(run -> run.updated != tick);
    }

    // Reuse the assembled model itself so corners, ramps and all four rotations match exactly.
    private static List<Drum> readDrums(Minecraft mc, ClientLevel level, BlockPos p, Shape shape) {
        var model = com.l1ght.samidare.client.model.SceneBake261.block(shape.state);
        var data = LayeredModel.data(model, level,p,shape.state,ModelData.EMPTY);
        Direction from = LinePorts.first(shape.ports), to = LinePorts.first(shape.ports ^ LinePorts.bit(from));
        var travel = Vec3.atLowerCornerOf(to.getUnitVec3i()).subtract(Vec3.atLowerCornerOf(from.getUnitVec3i()));
        var result = new ArrayList<Drum>();
        for (var q : LayeredModel.quads(model, shape.state,null,RandomSource.create(0),data,net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock())) {
            if (q.getDirection() != Direction.UP) continue;
            var id = q.getSprite().contents().name();
            if (!id.getNamespace().equals(Samidare.MOD_ID) || !(id.getPath().equals("block/district/roller")
                    || id.getPath().equals("block/district/oiled"))) continue;
            Vec3 origin = point(q,0), a = point(q,1).subtract(origin), b = point(q,3).subtract(origin);
            // Skip the underframe, tie bars and the adapter plate below the actual rollers.
            if (origin.y < .68 || Math.min(a.lengthSqr(),b.lengthSqr()) > .011) continue;
            if (a.lengthSqr() > b.lengthSqr()) {
                origin = point(q,1); b = a.scale(-1); a = point(q,2).subtract(origin);
            }
            Vec3 normal = a.cross(b).normalize();
            if (normal.y < .8) continue;
            result.add(new Drum(origin.add(normal.scale(.00085)),a,b,normal,q.getSprite(),a.dot(travel)>0?1:-1));
        }
        return List.copyOf(result);
    }
    private static Vec3 point(SceneQuad quad, int n) {
        int[] v=quad.getVertices(); int i=n*STRIDE+POSITION;
        return new Vec3(Float.intBitsToFloat(v[i]),Float.intBitsToFloat(v[i+1]),Float.intBitsToFloat(v[i+2]));
    }
    private record Drum(Vec3 origin, Vec3 along, Vec3 axle, Vec3 normal, TextureAtlasSprite steel, int sign) {
        void draw(VertexConsumer out, PoseStack.Pose pose, int light, float phase) {
            // Sweep a single worn patch around the roller. Leave stationary end bearings visible.
            double angle = sign * phase * (2*Math.PI);
            if (Math.cos(angle) <= 0) return;
            double centre = .5 + .5*Math.sin(angle), radius = .14*Math.cos(angle);
            double l = Math.max(0,centre-radius), r = Math.min(1,centre+radius);
            vertex(out,pose,light,l,.06,0,.06); vertex(out,pose,light,r,.06,.03,.06);
            vertex(out,pose,light,r,.94,.03,.56); vertex(out,pose,light,l,.94,0,.56);
        }
        void vertex(VertexConsumer out, PoseStack.Pose pose, int light, double t, double v, double u, double row) {
            float x=(float)(origin.x()+t*along.x()+v*axle.x()), y=(float)(origin.y+t*along.y+v*axle.y);
            float z=(float)(origin.z()+t*along.z()+v*axle.z());
            out.addVertex(pose,x,y,z).setColor(192,192,192,255).setUv(steel.getU((float)u),steel.getV((float)row))
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(pose,(float)normal.x(),(float)normal.y,(float)normal.z());
        }
    }
    public static void draw(net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext event) {
        if (current.active.isEmpty()) return;
        var camera=net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().position();
        var pose=event.poseStack();
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var layer=net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
        float delta=net.minecraft.client.Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        VertexConsumer out=null;
        for (var e:current.active.entrySet()) {
            var p=e.getKey(); var run=e.getValue();
            if (!event.levelState().cameraRenderState.cullFrustum.isVisible(run.bounds)) continue;
            if (out==null) out=buffers.getBuffer(layer);
            pose.pushPose(); pose.translate(p.getX()-camera.x(),p.getY()-camera.y,p.getZ()-camera.z());
            float phase=run.phase+delta*run.rate;
            for (var drum:run.drums) { drum.draw(out,pose.last(),run.light,phase); phase+=.379f; }
            pose.popPose();
        }
        if (out!=null) buffers.endBatch(layer);
    }
}
