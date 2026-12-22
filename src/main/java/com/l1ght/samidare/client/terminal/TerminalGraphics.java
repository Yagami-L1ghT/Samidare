package com.l1ght.samidare.client.terminal;

import com.l1ght.samidare.client.model.*;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.l1ght.samidare.terminal.Terminals;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import com.l1ght.samidare.client.model.ModelIdentifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

final class TerminalGraphics implements AutoCloseable {
    static final int RASTER_SCALE = 2;
    record Geometry(String[] models, float[] panel, int[] resolution, float[] hinge, float tilt, float height,
                    Map<String, float[]> keys) {}

    private static final Map<Terminals.Device, Geometry> DEVICES = loadGeometry();
    private final Geometry geometry;
    private final Terminals.Device device;
    private TerminalSurface surface;
    private Matrix4f frame = new Matrix4f();
    private Matrix4f lid = new Matrix4f();
    private Matrix4f deskInverse;

    TerminalGraphics(Terminals.Device device) {
        this.device = device;
        this.geometry = DEVICES.get(device);
    }

    static Geometry geometry(Terminals.Device device) { return DEVICES.get(device); }

    static ModelIdentifier model(String id) {
        return ModelEvent.standalone(Terminals.id("block/terminal/" + id));
    }

    private static Map<Terminals.Device, Geometry> loadGeometry() {
        var path = "/assets/samidare/terminal/devices.json";
        try (var in = new InputStreamReader(Objects.requireNonNull(TerminalGraphics.class.getResourceAsStream(path)), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, new TypeToken<Map<Terminals.Device, Geometry>>() {}.getType());
        } catch (java.io.IOException error) {
            throw new IllegalStateException(path, error);
        }
    }

    int width() { return geometry.resolution[0]; }
    int height() { return geometry.resolution[1]; }

    void paint(Consumer<GuiGraphicsExtractor> screen) {
        if (surface == null) surface = new TerminalSurface(width(), height(), RASTER_SCALE);
        surface.paint(screen);
    }

    void pose(int width, int height, long openedAt) {
        float progress = Mth.clamp((System.nanoTime() - openedAt) / 290_000_000f, 0, 1);
        float ease = 1 - (1 - progress) * (1 - progress) * (1 - progress);
        boolean laptop = device == Terminals.Device.LAPTOP;
        boolean phone = device == Terminals.Device.PHONE;
        float scale = Math.min(width * (phone ? .85f : .91f), height * 14.3f / geometry.height) * (0.85f + 0.15f * ease);
        float centerY = laptop ? 5.15f : 8;
        frame = new Matrix4f().translate(width * .5f, height * .49f + (1 - ease) * height * .30f, 650)
                .scale(scale, -scale, scale)
                .rotateX((laptop ? 22 : 6) * Mth.DEG_TO_RAD)
                .rotateY((phone ? 3 : -3) * Mth.DEG_TO_RAD).translate(-.5f, -centerY / 16, -.5f);
        float tilt = phone ? geometry.tilt + (150 - geometry.tilt) * (1 - ease) : geometry.tilt;
        float[] h = geometry.hinge;
        lid = new Matrix4f(frame).translate(h[0] / 16, h[1] / 16, h[2] / 16)
                .rotateX(tilt * Mth.DEG_TO_RAD).translate(-h[0] / 16, -h[1] / 16, -h[2] / 16);
    }

    Vector2f pointer(double x, double y) {
        return pointer(x, y, true);
    }

    Vector2f pointer(double x, double y, boolean withinPanel) {
        if (device == Terminals.Device.LAPTOP) return deskPointer(x, y, withinPanel);
        var hit = pick(lid, geometry.panel, x, y, withinPanel);
        return hit == null ? null : hit.mul(width(), height());
    }

    String keyAt(double x, double y) {
        if (device == Terminals.Device.LAPTOP) return "";
        for (var key : geometry.keys.entrySet()) {
            if (pick(frame, key.getValue(), x, y, true) != null) return key.getKey();
        }
        return "";
    }

    private Vector2f deskPointer(double x, double y, boolean withinPanel) {
        if (deskInverse == null) return null;
        var window = Minecraft.getInstance().getWindow();
        float nx = (float)(x / (window.getWidth() / window.getGuiScale()) * 2 - 1);
        float ny = (float)(1 - y / (window.getHeight() / window.getGuiScale()) * 2);
        var near = deskInverse.transformProject(new Vector3f(nx, ny, -1));
        var ray = deskInverse.transformProject(new Vector3f(nx, ny, 1)).sub(near);
        float[] r = geometry.panel;
        if (Math.abs(ray.z) < 0.0001f) return null;
        float d = (r[4] / 16 - near.z) / ray.z;
        if (d <= 0 || ray.z >= 0) return null;
        var p = near.fma(d, ray).mul(16);
        if (withinPanel && (p.x < r[0] || p.x >= r[2] || p.y < r[1] || p.y >= r[3])) return null;
        return new Vector2f((p.x - r[0]) / (r[2] - r[0]) * width(), (r[3] - p.y) / (r[3] - r[1]) * height());
    }

    static Matrix4f deskGeometry(BlockPos pos, Direction facing, net.minecraft.world.phys.Vec3 offset, float deskHeight) {
        var geometry = geometry(Terminals.Device.LAPTOP);
        float[] h = geometry.hinge;
        return new Matrix4f().translate((float)(pos.getX() - offset.x), (float)(pos.getY() - offset.y) + deskHeight,
                        (float)(pos.getZ() - offset.z))
                .translate(.5f, 0, .5f).rotateY(-facing.toYRot() * Mth.DEG_TO_RAD).translate(-.5f, 0, -.5f)
                .translate(h[0] / 16, h[1] / 16, h[2] / 16).rotateX(geometry.tilt * Mth.DEG_TO_RAD)
                .translate(-h[0] / 16, -h[1] / 16, -h[2] / 16);
    }

    void drawDesk(BlockPos pos, Direction facing, float deskHeight, net.minecraft.world.phys.Vec3 cameraPos,
                  Matrix4f modelView, Matrix4f projection) {
        var local = deskGeometry(pos, facing, cameraPos, deskHeight);
        var view = new Matrix4f(modelView).mul(local);
        deskInverse = new Matrix4f(projection).mul(view).invert();
        if (surface == null) return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        var layer = drawTexture(buffers, view, geometry.panel);
        buffers.endBatch(layer);
    }

    private static Vector2f pick(Matrix4f matrix, float[] r, double x, double y, boolean withinPanel) {
        var top = vertex(matrix, r[0], r[3], r[4]);
        var spanX = vertex(matrix, r[2], r[3], r[4]).sub(top);
        var spanY = vertex(matrix, r[0], r[1], r[4]).sub(top);
        float det = spanX.x * spanY.y - spanY.x * spanX.y;
        if (det <= .001f) return null;
        float dx = (float)x - top.x, dy = (float)y - top.y;
        float u = (dx * spanY.y - dy * spanY.x) / det;
        float v = (dy * spanX.x - dx * spanX.y) / det;
        return withinPanel && (u < 0 || v < 0 || u >= 1 || v >= 1) ? null : new Vector2f(u, v);
    }

    void draw(GuiGraphicsExtractor gui, InteractionHand held, String key, boolean pressed) {
        var mc = Minecraft.getInstance();
        gui.nextStratum();
        var pass = surface.hardware(gui, gui.guiWidth(), gui.guiHeight());
        var buffers = pass.mesh;
        drawHands(mc, pass.nodes, held);
        for (int i = 0; i < geometry.models.length; i++)
            drawHardware(mc, buffers, geometry.models[i], i == 1 ? lid : frame);
        if (device == Terminals.Device.PHONE) {
            geometry.keys.forEach((button, bounds) -> {
                var position = pressed && button.equals(key) ? new Matrix4f(frame).translate(0, 0, -.14f / 16) : frame;
                drawHardware(mc, buffers, "phone_key_" + button, position);
            });
        }
        float[] r = geometry.panel;
        var top = vertex(lid, r[0], r[3], r[4]);
        var right = vertex(lid, r[2], r[3], r[4]);
        var bottom = vertex(lid, r[0], r[1], r[4]);
        if ((right.x - top.x) * (bottom.y - top.y) - (right.y - top.y) * (bottom.x - top.x) > 0)
            drawTexture(buffers, lid, r);
        float[] control = geometry.keys.get(key);
        if (control != null && (!pressed || device != Terminals.Device.PHONE)) {
            gui.nextStratum();
            com.l1ght.samidare.client.Draw261.gui(gui, (pose, out) -> drawKey(out, control, pressed));
        }
    }

    private static void drawHardware(Minecraft mc, MultiBufferSource buffers, String model, Matrix4f transform) {
        var pose = new PoseStack();
        pose.mulPose(transform);
        var baked = com.l1ght.samidare.client.model.SceneBake261.get(model(model));
        var layer = net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
        com.l1ght.samidare.client.model.Mesh261.render(pose.last(), buffers.getBuffer(layer), null,
                baked, 1, 1, 1, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }

    private void drawHands(Minecraft mc, net.minecraft.client.renderer.SubmitNodeCollector buffers, InteractionHand held) {
        if (mc.player.isInvisible() || !(mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof AvatarRenderer renderer)) return;
        if (device == Terminals.Device.TABLET) {
            grip(mc, renderer, buffers, HumanoidArm.LEFT, 1.03f, 3.85f);
            grip(mc, renderer, buffers, HumanoidArm.RIGHT, 14.97f, 3.85f);
        } else {
            var arm = held == InteractionHand.MAIN_HAND ? mc.player.getMainArm() : mc.player.getMainArm().getOpposite();
            grip(mc, renderer, buffers, arm, arm == HumanoidArm.RIGHT ? 10.94f : 5.06f, 2.35f);
        }
    }

    private void grip(Minecraft mc, AvatarRenderer renderer, net.minecraft.client.renderer.SubmitNodeCollector buffers, HumanoidArm arm, float x, float y) {
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        var pose = new PoseStack();
        pose.mulPose(new Matrix4f(frame).translate(x / 16, y / 16, 8.12f / 16)
                .rotateZ(side * 24 * Mth.DEG_TO_RAD).rotateX(-32 * Mth.DEG_TO_RAD)
                .scale(.48f, .67f, .48f).translate(side * 6 / 16, -.72f, 0));
        var skin = mc.player.getSkin().body().texturePath();
        if (arm == HumanoidArm.RIGHT) renderer.renderRightHand(pose, buffers, net.minecraft.util.LightCoordsUtil.FULL_BRIGHT, skin,
                mc.player.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE));
        else renderer.renderLeftHand(pose, buffers, net.minecraft.util.LightCoordsUtil.FULL_BRIGHT, skin,
                mc.player.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE));
    }

    private net.minecraft.client.renderer.rendertype.RenderType drawTexture(MultiBufferSource buffers, Matrix4f matrix, float[] r) {
        var layer = net.minecraft.client.renderer.rendertype.RenderTypes.text(surface.id());
        var mesh = buffers.getBuffer(layer);
        int light = net.minecraft.util.LightCoordsUtil.FULL_BRIGHT;
        mesh.addVertex(vertex(matrix, r[0], r[3], r[4])).setColor(-1).setUv(0, 1).setLight(light);
        mesh.addVertex(vertex(matrix, r[0], r[1], r[4])).setColor(-1).setUv(0, 0).setLight(light);
        mesh.addVertex(vertex(matrix, r[2], r[1], r[4])).setColor(-1).setUv(1, 0).setLight(light);
        mesh.addVertex(vertex(matrix, r[2], r[3], r[4])).setColor(-1).setUv(1, 1).setLight(light);
        return layer;
    }

    private void drawKey(MultiBufferSource buffers, float[] r, boolean pressed) {
        int color = pressed ? 0x885b291b : 0x80ffd39c;
        var mesh = buffers.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads());
        mesh.addVertex(vertex(frame, r[0], r[3], r[4])).setColor(color);
        mesh.addVertex(vertex(frame, r[0], r[3] - .16f, r[4])).setColor(color);
        mesh.addVertex(vertex(frame, r[2], r[3] - .16f, r[4])).setColor(color);
        mesh.addVertex(vertex(frame, r[2], r[3], r[4])).setColor(color);
    }

    private static Vector3f vertex(Matrix4f m, float x, float y, float z) {
        return m.transformPosition(new Vector3f(x / 16, y / 16, z / 16));
    }

    @Override public void close() {
        if (surface != null) surface.close();
        surface = null;
    }
}
