package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.board.BoardDrawing;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.LinkedHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;

/** Lazy sheets, independent of the block atlas. One quad per painted cell, no stroke replay. */
@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class DrawingAtlas extends AbstractTexture {
    private static final int SIDE = 1024;
    private static final DrawingAtlas[] sheets = new DrawingAtlas[3];
    private static long frame;
    private static int uploads;
    private final int size, stride;
    private final NativeImage tile;
    private final ResourceLocation id;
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
        id = new ResourceLocation(Samidare.MOD_ID, "drawing/page_" + size);
        TextureUtil.prepareImage(getId(), SIDE, SIDE);
        Minecraft.getInstance().getTextureManager().register(id, this);
    }
    @SubscribeEvent public static void frame(net.minecraftforge.event.TickEvent.RenderTickEvent event) { if (event.phase != net.minecraftforge.event.TickEvent.Phase.START) return; frame++; uploads = 0; }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }
    static void clear() {
        for (int i = 0; i < sheets.length; i++) if (sheets[i] != null) {
            Minecraft.getInstance().getTextureManager().release(sheets[i].id);
            sheets[i] = null;
        }
    }
    @Override public void load(ResourceManager manager) {}
    @Override public void close() { tile.close(); releaseId(); }
    static int abgr(int ink) {
        int c = BoardDrawing.color(ink);
        return (c & 0xff00ff00) | (c & 255) << 16 | (c >> 16 & 255);
    }
    private Slot upload(BoardDrawing image, int w, int h) {
        if (uploads >= 24) return null;
        Slot slot;
        if (slots.size() == stride * stride) {
            if (slots.values().iterator().next().used >= frame - 1) return null;
            slot = slots.remove(slots.keySet().iterator().next());
        } else slot = new Slot(slots.size() % stride * size, slots.size() / stride * size);
        uploads++;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            tile.setPixelRGBA(x, y, abgr(image.pixel(x * image.width / w, y * image.height / h)));
        }
        bind();
        tile.upload(0, slot.x, slot.y, 0, 0, w, h, false, true, false, false);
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
            var out = buffers.getBuffer(RenderType.entityCutoutNoCull(page.id));
            vertex(out, pose, 0, 0, l, t, light);
            vertex(out, pose, 0, h, l, b, light);
            vertex(out, pose, w, h, r, b, light);
            vertex(out, pose, w, 0, r, t, light);
            return;
        }
    }
    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float u, float v, int light) {
        out.vertex(pose.pose(), x, y, 0).color(-1).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light).normal(pose.normal(), 0, 0, -1).endVertex();
    }
}
