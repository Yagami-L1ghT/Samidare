package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.board.BoardDrawing;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.textures.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.LinkedHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Lazy sheets, independent of the block atlas. One quad per painted cell, no stroke replay. */
@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class DrawingAtlas extends AbstractTexture {
    private static final int SIDE = 1024;
    private static final DrawingAtlas[] sheets = new DrawingAtlas[3];
    private static long frame;
    private static int uploads;
    private final int size, stride;
    private final NativeImage tile;
    private final Identifier id;
    private final LinkedHashMap<BoardDrawing, Slot> slots = new LinkedHashMap<>(32, .75f, true);
    private static final class Slot {
        final int x, y;
        long used;
        Slot(int x, int y) { this.x = x; this.y = y; }
    }
    private DrawingAtlas(int size) {
        this.size = size;
        stride = SIDE / size;
        tile = new NativeImage(size, size, false);
        id = Identifier.fromNamespaceAndPath(Samidare.MOD_ID, "drawing/page_" + size);
        var device = com.mojang.blaze3d.systems.RenderSystem.getDevice();
        texture = device.createTexture(() -> id.toString(), GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8, SIDE, SIDE, 1, 1);
        textureView = device.createTextureView(texture);
        sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        Minecraft.getInstance().getTextureManager().register(id, this);
    }
    @SubscribeEvent public static void frame(RenderFrameEvent.Pre event) { frame++; uploads = 0; }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }
    static void clear() {
        for (int i = 0; i < sheets.length; i++) if (sheets[i] != null) {
            Minecraft.getInstance().getTextureManager().release(sheets[i].id);
            sheets[i] = null;
        }
    }
    @Override public void close() { tile.close(); super.close(); }
    static int abgr(int ink) {
        int c = BoardDrawing.color(ink);
        return (c & 0xff00ff00) | (c & 255) << 16 | (c >> 16 & 255);
    }
    private Slot upload(BoardDrawing image, int w, int h) {
        if (uploads >= 24) return null;
        Slot slot;
        if (slots.size() == stride * stride) {
            if (slots.firstEntry().getValue().used >= frame - 1) return null;
            slot = slots.pollFirstEntry().getValue();
        } else slot = new Slot(slots.size() % stride * size, slots.size() / stride * size);
        uploads++;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            tile.setPixelABGR(x, y, abgr(image.pixel(x * image.width / w, y * image.height / h)));
        }
        com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, tile, 0, 0, slot.x, slot.y, w, h, 0, 0);
        slots.put(image, slot);
        return slot;
    }
    static void draw(BoardDrawing ink, PoseStack.Pose pose, MultiBufferSource buffers, int light, float w, float h) {
        int edge = Math.max(ink.width, ink.height);
        for (int i = edge <= 64 ? 0 : edge <= 128 ? 1 : 2; i >= 0; i--) {
            if (sheets[i] == null) sheets[i] = new DrawingAtlas(64 << i);
            DrawingAtlas page = sheets[i];
            int tw = Math.min(ink.width, page.size), th = Math.min(ink.height, page.size);
            var slot = page.slots.get(ink);
            if (slot == null) slot = page.upload(ink, tw, th);
            if (slot == null) {
                if (uploads >= 24) return;
                continue; // Fall back to smaller tiles when all larger ones are already visible.
            }
            slot.used = frame;
            float l = (slot.x + .01f) / SIDE, r = (slot.x + tw - .01f) / SIDE;
            float t = (slot.y + .01f) / SIDE, b = (slot.y + th - .01f) / SIDE;
            var out = buffers.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(page.id));
            vertex(out, pose, 0, 0, l, t, light);
            vertex(out, pose, 0, h, l, b, light);
            vertex(out, pose, w, h, r, b, light);
            vertex(out, pose, w, 0, r, t, light);
            return;
        }
    }
    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float u, float v, int light) {
        out.addVertex(pose, x, y, 0).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, 0, 0, -1);
    }
}
