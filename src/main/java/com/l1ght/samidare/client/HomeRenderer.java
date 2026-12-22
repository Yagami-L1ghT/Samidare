package com.l1ght.samidare.client;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.client.sra.DynamicRenderPolicy;
import com.l1ght.samidare.home.*;
import com.l1ght.samidare.tabletop.SurfaceDevices;
import com.l1ght.samidare.tabletop.Tabletop;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.l1ght.samidare.client.model.ModelIdentifier;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.model.data.ModelData;

/** Only the moving plate, travelling disc, handwritten labels and paired screen are dynamic. */
final class HomeRenderer implements com.l1ght.samidare.client.Renderer261<HomeMemory> {
    private static final ModelIdentifier DISC =
            ModelIdentifier.standalone(Tabletop.key("block/homecoming/robot_vacuum__robot"));
    private static final ModelIdentifier PLATE =
            ModelIdentifier.standalone(Tabletop.key("block/homecoming/assembled/carousel"));
    private static final net.minecraft.client.renderer.rendertype.RenderType CHANNEL =
            net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(Tabletop.key("textures/gui/home_channel.png"));
    private final RandomSource random = RandomSource.create(42);

    HomeRenderer(BlockEntityRendererProvider.Context context) {}

    static void models(com.l1ght.samidare.client.model.SceneBake261.Register event) {
        event.register(DISC);
        event.register(PLATE);
    }

    @Override
    public boolean shouldRender(HomeMemory m, net.minecraft.world.phys.Vec3 camera) {
        if (!(m.getBlockState().getBlock() instanceof HomeBlock b)) return false;
        var s = m.getBlockState();
        return switch (b.id) {
            case "moving_carton", "waste_sorting_unit" ->
                    (!m.labels[0].isEmpty() || !m.labels[1].isEmpty() || !m.labels[2].isEmpty())
                            && m.getBlockPos().distToCenterSqr(camera) < 24 * 24;
            case "microwave_oven" ->
                    b.key(s).endsWith("running")
                            && DynamicRenderPolicy.draw(m, DynamicRenderPolicy.Part.HOME_DETAIL);
            case "robot_vacuum" ->
                    b.mode(s) == 1 && Renderer261.super.shouldRender(m, camera);
            case "water_heater" ->
                    m.target != null
                            && HomePower.active(s)
                            && m.target.distToCenterSqr(camera) < 32 * 32;
            case "game_console" ->
                    m.target != null
                            && HomePower.active(s)
                            && Renderer261.super.shouldRender(m, camera);
            default -> false;
        };
    }

    @Override
    public AABB getRenderBoundingBox(HomeMemory m) {
        var box = new AABB(m.getBlockPos());
        var s = m.getBlockState();
        if (s.getBlock() instanceof HomeBlock b) {
            if (b.id.equals("water_heater") && m.target != null && HomePower.active(s))
                return box.minmax(new AABB(m.target).inflate(1, 0, 1));
            if (b.id.equals("game_console") && m.target != null)
                return box.minmax(new AABB(m.target).inflate(0, 1, 0));
            if (b.id.equals("robot_vacuum")) {
                var f = s.getValue(FACING);
                return box.expandTowards(f.getStepX() * 3, 0, f.getStepZ() * 3);
            }
            if (b.id.equals("microwave_oven")) return box.expandTowards(0, -1, 0);
        }
        return box;
    }

    @Override
    public void render(
            HomeMemory m,
            float partial,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        var l = m.getLevel();
        var s = m.getBlockState();
        if (l == null || !(s.getBlock() instanceof HomeBlock b)) return;
        if (b.id.equals("water_heater")) {
            water(m, partial, pose, buffers);
            return;
        }
        if (b.id.equals("game_console")) {
            screen(m, pose, buffers);
            return;
        }
        pose.pushPose();
        pose.translate(.5, SurfaceDevices.offset(s, l, m.getBlockPos()), .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(s.getValue(FACING).getOpposite())));
        pose.translate(-.5, 0, -.5);
        if (b.id.equals("microwave_oven") && b.key(s).endsWith("running")) {
            pose.translate(6.75 / 16, 0, 7.75 / 16);
            pose.mulPose(Axis.YP.rotationDegrees((l.getGameTime() % 60 + partial) * 6));
            pose.translate(-6.75 / 16, 0, -7.75 / 16);
            model(PLATE, s, pose, buffers, light, overlay);
        } else if (b.id.equals("robot_vacuum") && b.mode(s) == 1) {
            double progress = Math.clamp((l.getGameTime() - m.stamp + partial) / 5f, 0, 1);
            double distance =
                    m.travel == 0 ? 0 : (m.travel + (m.returning ? 1 : -1) * (1 - progress)) * .25;
            pose.translate(0, 0, distance);
            model(DISC, s, pose, buffers, light, overlay);
        } else if (b.id.equals("moving_carton") || b.id.equals("waste_sorting_unit")) {
            boolean carton = b.id.equals("moving_carton");
            int count = carton ? 1 : b.mode(s) < 3 ? 2 : 3;
            var font = Minecraft.getInstance().font;
            for (int i = 0; i < count; i++)
                if (!m.labels[i].isEmpty()) {
                    var text = m.labels[i];
                    int width = Math.max(1, font.width(text));
                    float scale = Math.min(.011f, .78f / count / width);
                    pose.pushPose();
                    int open = b.mode(s) - (count == 3 ? 3 : 0);
                    pose.translate(
                            (i + .5) / count,
                            .46,
                            carton ? .865 : (open == i + 1 ? b.specDepth(s) : 13.32) / 16);
                    pose.scale(scale, -scale, scale);
                    font.drawInBatch(
                            text,
                            -width * .5f,
                            -4,
                            0xFF302820,
                            false,
                            pose.last().pose(),
                            buffers,
                            Font.DisplayMode.NORMAL,
                            0,
                            light);
                    pose.popPose();
                }
        }
        pose.popPose();
    }

    private void model(
            ModelIdentifier id,
            BlockState s,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        var mc = Minecraft.getInstance();
        var model = com.l1ght.samidare.client.model.SceneBake261.get(id);
        random.setSeed(42);
        for (var layer : model.getRenderTypes(s, random, ModelData.EMPTY)) {
            var out = buffers.getBuffer(com.l1ght.samidare.client.model.Mesh261.entity(layer, false));
            com.l1ght.samidare.client.model.Mesh261.render(
                            pose.last(),
                            out,
                            s,
                            model,
                            1,
                            1,
                            1,
                            light,
                            overlay,
                            ModelData.EMPTY,
                            layer);
        }
    }

    // Offload the rising water to one four-vertex client quad. No temporary fluid, new
    // water-level states, packets per frame, or ticking block entity in the tub itself.
    private static void water(
            HomeMemory m, float partial, PoseStack pose, MultiBufferSource buffers) {
        var l = m.getLevel();
        var pos = m.target;
        if (l == null
                || pos == null
                || !l.hasChunkAt(pos)
                || m.stamp <= 0
                || !HomePower.active(m.getBlockState())) return;
        var tub = l.getBlockState(pos);
        boolean old = tub.getBlock() instanceof com.l1ght.samidare.block.BathtubBlock;
        if (!old && !Tabletop.id(tub).equals("unit_bath") || HomeLinks.filled(tub)) return;
        var sprite =
                net.minecraft.client.Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.BLOCKS).getSprite(
                        net.minecraft.resources.Identifier.withDefaultNamespace(
                                "block/water_still"));
        if (sprite == null) return;
        float progress = Math.clamp(1 - (m.stamp - l.getGameTime() - partial) / 80f, 0, 1);
        float y = old ? 3.25f + 8.21f * progress : 1.3f + 7.46f * progress;
        float x0 = old ? 2.4f : 2.2f,
                x1 = old ? 25.55f : 29.8f,
                z0 = old ? 3.2f : 2.42f,
                z1 = old ? 13.6f : 14.2f;
        var dir = tub.getValue(FACING);
        var delta = pos.subtract(m.getBlockPos());
        pose.pushPose();
        pose.translate(delta.getX() + .5, delta.getY() + y / 16, delta.getZ() + .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(old ? dir : dir.getOpposite())));
        if (old && com.l1ght.samidare.block.MultiBlock.reflected(tub)) pose.scale(-1, 1, 1);
        pose.translate(-.5, 0, -.5);
        var out =
                buffers.getBuffer(
                        net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucent(
                                net.minecraft.client.renderer.texture.TextureAtlas
                                        .LOCATION_BLOCKS));
        int light = LevelRenderer.getLightCoords(l, pos);
        var mat = pose.last();
        surface(out, mat, x0, z0, sprite.getU0(), sprite.getV0(), light);
        surface(out, mat, x0, z1, sprite.getU0(), sprite.getV1(), light);
        surface(out, mat, x1, z1, sprite.getU1(), sprite.getV1(), light);
        surface(out, mat, x1, z0, sprite.getU1(), sprite.getV0(), light);
        pose.popPose();
    }

    private static void surface(
            VertexConsumer out, PoseStack.Pose mat, float x, float z, float u, float v, int light) {
        out.addVertex(mat, x / 16, 0, z / 16)
                .setColor(0xc58dced7)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(mat, 0, 1, 0);
    }

    private static void screen(HomeMemory m, PoseStack pose, MultiBufferSource buffers) {
        var q = m.target;
        var l = m.getLevel();
        if (q == null || l == null || !l.hasChunkAt(q) || q.distSqr(m.getBlockPos()) > 64) return;
        var tv = l.getBlockState(q);
        if (!HomeLinks.television(tv) || !tv.getValue(BlockStateProperties.LIT)) return;
        BlockPos delta = q.subtract(m.getBlockPos());
        boolean wall = Tabletop.id(tv).equals("television_wall");
        pose.pushPose();
        pose.translate(
                delta.getX() + .5,
                delta.getY() + .49375 + SurfaceDevices.offset(tv, l, q),
                delta.getZ() + .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(tv.getValue(FACING))));
        pose.translate(0, 0, (wall ? 4.635 : -1.45) / 16);
        var out = buffers.getBuffer(CHANNEL);
        float u = m.alternate ? .5f : 0;
        pixel(out, pose.last(), -.42f, .236f, u, 0);
        pixel(out, pose.last(), .42f, .236f, u + .5f, 0);
        pixel(out, pose.last(), .42f, -.236f, u + .5f, 1);
        pixel(out, pose.last(), -.42f, -.236f, u, 1);
        pose.popPose();
    }

    private static void pixel(
            VertexConsumer out, PoseStack.Pose p, float x, float y, float u, float v) {
        out.addVertex(p, x, y, 0)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(net.minecraft.util.LightCoordsUtil.FULL_BRIGHT)
                .setNormal(p, 0, 0, -1);
    }
}
