package com.l1ght.samidare.client.terminal;

import com.l1ght.samidare.client.model.*;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.l1ght.samidare.terminal.Terminals;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

final class TerminalGraphics implements AutoCloseable {
    static final int RASTER_SCALE = 2;
    private static final int SHADER_TEXTURE_SLOTS = 12;
    record Geometry(String[] models, float[] panel, int[] resolution, float[] hinge, float tilt, float height,
                    Map<String, float[]> keys) {}

    private static final Map<Terminals.Device, Geometry> DEVICES = loadGeometry();
    private final Geometry geometry;
    private final Terminals.Device device;
    private TextureTarget target;
    private Matrix4f frame = new Matrix4f();
    private Matrix4f lid = new Matrix4f();
    private Matrix4f deskInverse;

    TerminalGraphics(Terminals.Device device) {
        this.device = device;
        this.geometry = DEVICES.get(device);
    }

    static Geometry geometry(Terminals.Device device) { return DEVICES.get(device); }

    static net.minecraft.resources.ResourceLocation model(String id) {
        return (Terminals.id("block/terminal/" + id));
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

    void paint(Consumer<GuiGraphics> screen) {
        var mc = Minecraft.getInstance();
        int drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        int activeTexture = GlStateManager._getActiveTexture();
        int boundTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int[] shaderTextures = new int[SHADER_TEXTURE_SLOTS];
        for (int slot = 0; slot < shaderTextures.length; slot++) shaderTextures[slot] = RenderSystem.getShaderTexture(slot);
        var shader = RenderSystem.getShader();
        if (target == null) {
            target = new TextureTarget(width() * RASTER_SCALE, height() * RASTER_SCALE, true, Minecraft.ON_OSX);
            target.setClearColor(0.92f, 0.87f, 0.77f, 1);
            target.setFilterMode(GL11.GL_LINEAR);
        }
        var projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var sorter = RenderSystem.getVertexSorting();
        var modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.setIdentity();
        modelView.translate(0, 0, -3000);
        try {
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, width(), height(), 0, 1000, 8000), VertexSorting.ORTHOGRAPHIC_Z);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            var gui = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
            screen.accept(gui);
            gui.flush();
            GlStateManager._bindTexture(target.getColorTextureId());
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
            GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        } finally {
            modelView.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection, sorter);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
            GlStateManager._viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            GlStateManager._activeTexture(activeTexture);
            GlStateManager._bindTexture(boundTexture);
            for (int slot = 0; slot < shaderTextures.length; slot++) RenderSystem.setShaderTexture(slot, shaderTextures[slot]);
            RenderSystem.setShader(() -> shader);
        }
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

    void drawDesk(BlockPos pos, Direction facing, float deskHeight, net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext event) {
        var local = deskGeometry(pos, facing, event.camera().getPosition(), deskHeight);
        var view = new Matrix4f(event.matrixStack().last().pose()).mul(local);
        var projection = event.projectionMatrix();
        deskInverse = new Matrix4f(projection).mul(view).invert();
        if (target == null) return;
        var model = RenderSystem.getModelViewStack();
        var priorProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var sorter = RenderSystem.getVertexSorting();
        model.pushPose();
        model.setIdentity();
        try {
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
            drawTexture(target.getColorTextureId(), view, geometry.panel);
        } finally {
            model.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(priorProjection, sorter);
        }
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

    void draw(GuiGraphics gui, InteractionHand held, String key, boolean pressed) {
        var mc = Minecraft.getInstance();
        gui.flush();
        RenderSystem.enableDepthTest();
        Lighting.setupFor3DItems();
        var buffers = gui.bufferSource();
        drawHands(mc, buffers, held);
        for (int i = 0; i < geometry.models.length; i++) {
            drawHardware(mc, buffers, geometry.models[i], i == 1 ? lid : frame);
        }
        if (device == Terminals.Device.PHONE) {
            geometry.keys.forEach((button, bounds) -> {
                var position = pressed && button.equals(key) ? new Matrix4f(frame).translate(0, 0, -.14f / 16) : frame;
                drawHardware(mc, buffers, "phone_key_" + button, position);
            });
        }
        buffers.endBatch();
        if (target != null) {
            float[] r = geometry.panel;
            var top = vertex(lid, r[0], r[3], r[4]);
            var right = vertex(lid, r[2], r[3], r[4]);
            var bottom = vertex(lid, r[0], r[1], r[4]);
            if ((right.x - top.x) * (bottom.y - top.y) - (right.y - top.y) * (bottom.x - top.x) > 0) {
                drawTexture(target.getColorTextureId(), lid, r);
            }
        }
        float[] control = geometry.keys.get(key);
        if (control != null && (!pressed || device != Terminals.Device.PHONE)) drawKey(control, pressed);
    }

    private static void drawHardware(Minecraft mc, MultiBufferSource buffers, String model, Matrix4f transform) {
        var pose = new PoseStack();
        pose.mulPoseMatrix(transform);
        var baked = net.fabricmc.fabric.api.client.model.BakedModelManagerHelper.getModel(mc.getModelManager(), model(model));
        var layer = RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(layer), null,
                baked, 1, 1, 1, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }

    private void drawHands(Minecraft mc, MultiBufferSource buffers, InteractionHand held) {
        if (mc.player.isInvisible() || !(mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof PlayerRenderer renderer)) return;
        if (device == Terminals.Device.TABLET) {
            grip(mc, renderer, buffers, HumanoidArm.LEFT, 1.03f, 3.85f);
            grip(mc, renderer, buffers, HumanoidArm.RIGHT, 14.97f, 3.85f);
        } else {
            var arm = held == InteractionHand.MAIN_HAND ? mc.player.getMainArm() : mc.player.getMainArm().getOpposite();
            grip(mc, renderer, buffers, arm, arm == HumanoidArm.RIGHT ? 10.94f : 5.06f, 2.35f);
        }
    }

    private void grip(Minecraft mc, PlayerRenderer renderer, MultiBufferSource buffers, HumanoidArm arm, float x, float y) {
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        var pose = new PoseStack();
        pose.mulPoseMatrix(new Matrix4f(frame).translate(x / 16, y / 16, 8.12f / 16)
                .rotateZ(side * 24 * Mth.DEG_TO_RAD).rotateX(-32 * Mth.DEG_TO_RAD)
                .scale(.48f, .67f, .48f).translate(side * 6 / 16, -.72f, 0));
        if (arm == HumanoidArm.RIGHT) renderer.renderRightHand(pose, buffers, LightTexture.FULL_BRIGHT, mc.player);
        else renderer.renderLeftHand(pose, buffers, LightTexture.FULL_BRIGHT, mc.player);
    }

    private static void drawTexture(int tex, Matrix4f matrix, float[] r) {
        int priorTexture = RenderSystem.getShaderTexture(0);
        var priorShader = RenderSystem.getShader();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        try {
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, tex);
            var mesh = Tesselator.getInstance().getBuilder();
            mesh.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            vertex(mesh, matrix, r[0], r[3], r[4]).uv(0, 1).color(-1).endVertex();
            vertex(mesh, matrix, r[0], r[1], r[4]).uv(0, 0).color(-1).endVertex();
            vertex(mesh, matrix, r[2], r[1], r[4]).uv(1, 0).color(-1).endVertex();
            vertex(mesh, matrix, r[2], r[3], r[4]).uv(1, 1).color(-1).endVertex();
            BufferUploader.drawWithShader(mesh.end());
        } finally {
            RenderSystem.setShaderTexture(0, priorTexture);
            RenderSystem.setShader(() -> priorShader);
            RenderSystem.enableCull();
        }
    }

    private void drawKey(float[] r, boolean pressed) {
        int color = pressed ? 0x885b291b : 0x80ffd39c;
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var mesh = Tesselator.getInstance().getBuilder();
        mesh.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        vertex(mesh, frame, r[0], r[3], r[4]).color(color).endVertex();
        vertex(mesh, frame, r[0], r[3] - .16f, r[4]).color(color).endVertex();
        vertex(mesh, frame, r[2], r[3] - .16f, r[4]).color(color).endVertex();
        vertex(mesh, frame, r[2], r[3], r[4]).color(color).endVertex();
        BufferUploader.drawWithShader(mesh.end());
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
    }

    private static Vector3f vertex(Matrix4f m, float x, float y, float z) {
        return m.transformPosition(new Vector3f(x / 16, y / 16, z / 16));
    }

    private static com.mojang.blaze3d.vertex.VertexConsumer vertex(com.mojang.blaze3d.vertex.VertexConsumer out, Matrix4f m, float x, float y, float z) {
        return out.vertex(m, x / 16, y / 16, z / 16);
    }

    @Override public void close() {
        if (target != null) {
            int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            int framebuffer = target.frameBufferId;
            int color = target.getColorTextureId(), depth = target.getDepthTextureId();
            for (int slot = 0; slot < SHADER_TEXTURE_SLOTS; slot++) {
                int id = RenderSystem.getShaderTexture(slot);
                if (id == color || id == depth) RenderSystem.setShaderTexture(slot, 0);
            }
            target.destroyBuffers();
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read == framebuffer ? 0 : read);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw == framebuffer ? 0 : draw);
            if (texture != color && texture != depth) GlStateManager._bindTexture(texture);
        }
        target = null;
    }
}
