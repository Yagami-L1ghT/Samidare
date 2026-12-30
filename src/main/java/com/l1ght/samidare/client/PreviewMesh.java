package com.l1ght.samidare.client;

import com.l1ght.samidare.client.model.*;
import com.l1ght.samidare.placement.BuildItem;
import com.l1ght.samidare.home.HomeBlock;
import com.l1ght.samidare.home.ToolRail;
import com.l1ght.samidare.tabletop.SurfaceStore;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import static com.l1ght.samidare.client.model.IQuadTransformer.*;

/** A single reusable model, translated at draw time as the cursor slides over a tabletop. */
record PreviewMesh(BlockPos origin, List<Part> parts, AABB bounds, AABB watch) {
    private static final ResourceLocation WHITE = new ResourceLocation("minecraft", "textures/misc/white.png");
    private static final float[] LIGHT = {1, 1, 1, 1};
    private static final int[] FULL = {LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT,
            LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT};
    private record Part(BlockPos relative, List<BakedQuad> quads) {}

    static PreviewMesh bake(Minecraft mc, BuildItem.Plan plan) {
        var origin = plan.cells().get(0).pos();
        var parts = new ArrayList<Part>();
        var random = RandomSource.create(42);
        AABB watch = new AABB(origin), bounds = null;
        for (var cell : plan.cells()) {
            var state = cell.state();
            var pos = cell.pos();
            var delta = pos.subtract(origin);
            watch = watch.minmax(new AABB(pos));
            var model = mc.getBlockRenderer().getBlockModel(state);
            if (cell.insert() != null) model = net.fabricmc.fabric.api.client.model.BakedModelManagerHelper.getModel(mc.getModelManager(), TabletopModel.model(
                    cell.insert().family().view(cell.insert().view()).modelPath()));
            // Do not reuse an existing item's edited number/view or register a projected tree in SRA.
            ModelData data = cell.insert() != null ? ModelData.EMPTY : SurfaceStore.small(state) && model instanceof TabletopModel table
                    ? table.previewData(state) : LayeredModel.data(model, mc.level, pos, state,
                    state.getBlock() instanceof com.l1ght.samidare.urban.StreetBlock
                            || state.getBlock() instanceof com.l1ght.samidare.block.ParkedTwoWheeler
                            || state.getBlock() instanceof com.l1ght.samidare.block.BicycleRack
                            ? com.l1ght.samidare.client.sra.StreetDetail.PREVIEW : ModelData.EMPTY);
            var faces = new ArrayList<BakedQuad>();
            long seed = state.getSeed(pos);
            for (var layer : LayeredModel.layers(model, state, random, data)) {
                for (int d = -1; d < 6; d++) {
                    random.setSeed(seed);
                    faces.addAll(LayeredModel.quads(model, state, d < 0 ? null : Direction.from3DDataValue(d), random, data, layer));
                }
            }
            if (state.getBlock() instanceof HomeBlock b && b.id.equals(ToolRail.ID) && b.mode(state) >= 2) {
                // The bare shelf is a shared, uncullable multipart component. Strip it
                // once when the aim changes; don't draw the whole shelf over the real one.
                var bare = b.with(state, 0);
                var shelf = mc.getBlockRenderer().getBlockModel(bare);
                var shared = new java.util.HashSet<>(LayeredModel.quads(shelf, bare, null, RandomSource.create(seed), ModelData.EMPTY, null));
                faces.removeIf(shared::contains);
            }
            if (state.getBlock() instanceof com.l1ght.samidare.block.BicycleRack) {
                var empty = com.l1ght.samidare.block.BicycleRack.empty(state);
                var base = mc.getBlockRenderer().getBlockModel(empty);
                var shared = new java.util.HashSet<>(LayeredModel.quads(base, empty,null,RandomSource.create(seed),ModelData.EMPTY,null));
                faces.removeIf(shared::contains);
            }
            if (faces.isEmpty()) continue;
            if (cell.insert() != null && cell.insert().turn()!=0)
                faces.replaceAll(q -> TabletopModel.rotatePreview(q,cell.insert().turn()));
            if (cell.diagonal()) faces.replaceAll(q -> TabletopModel.rotatePreview(q,4));
            parts.add(new Part(delta, faces));
            double x0=Double.POSITIVE_INFINITY, y0=x0, z0=x0, x1=-x0, y1=-y0, z1=-z0;
            for (var q : faces) {
                var v = q.getVertices();
                for (int j = POSITION; j < v.length; j += STRIDE) {
                    float x = Float.intBitsToFloat(v[j]), y = Float.intBitsToFloat(v[j+1]), z = Float.intBitsToFloat(v[j+2]);
                    x0=Math.min(x0,x); x1=Math.max(x1,x); y0=Math.min(y0,y); y1=Math.max(y1,y); z0=Math.min(z0,z); z1=Math.max(z1,z);
                }
            }
            var box = new AABB(x0,y0,z0,x1,y1,z1).move(delta);
            bounds = bounds == null ? box : bounds.minmax(box);
        }
        return new PreviewMesh(origin, parts, bounds == null ? watch.move(-origin.getX(), -origin.getY(), -origin.getZ()) : bounds,
                watch.inflate(2));
    }
    boolean near(BlockPos pos) { return watch.contains(pos.getX()+.5, pos.getY()+.5, pos.getZ()+.5); }

    void draw(Minecraft mc, net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext event, BuildItem.Plan plan) {
        boolean ok = plan.valid();
        var camera = event.camera().getPosition();
        var pose = new PoseStack();
        pose.mulPoseMatrix(event.matrixStack().last().pose());
        pose.translate(origin.getX()-camera.x+plan.offset().x, origin.getY()-camera.y+plan.offset().y+.001,
                origin.getZ()-camera.z+plan.offset().z);
        var source = mc.renderBuffers().bufferSource();
        var type = RenderType.entityTranslucentCull(ok ? TextureAtlas.LOCATION_BLOCKS : WHITE);
        var vertices = source.getBuffer(type);
        for (var part : parts) {
            pose.pushPose();
            pose.translate(part.relative.getX(), part.relative.getY(), part.relative.getZ());
            for (var face : part.quads) {
                var v=face.getVertices(); var normal=face.getDirection();
                for(int j=0;j<v.length;j+=STRIDE){
                    vertices.vertex(pose.last().pose(),Float.intBitsToFloat(v[j]),Float.intBitsToFloat(v[j+1]),Float.intBitsToFloat(v[j+2]))
                        .color(ok?.48f:1,ok?.91f:.095f,ok?1:.15f,ok?.56f:.46f)
                        .uv(Float.intBitsToFloat(v[j+UV0]),Float.intBitsToFloat(v[j+UV0+1]))
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                        .normal(pose.last().normal(),normal.getStepX(),normal.getStepY(),normal.getStepZ()).endVertex();
                }
            }
            pose.popPose();
        }
        source.endBatch(type);
        // A thin footprint stays legible even on black furniture. Invalid objects use a full warning frame.
        var lines = source.getBuffer(RenderType.lines());
        var b = bounds.inflate(.006);
        if (ok && !parts.isEmpty()) b = new AABB(b.minX, b.minY+.01, b.minZ, b.maxX, b.minY+.011, b.maxZ);
        LevelRenderer.renderLineBox(pose, lines, b, ok ? .14f : 1, ok ? .9f : .11f, ok ? 1 : .16f, .94f);
        source.endBatch(RenderType.lines());
    }
}
