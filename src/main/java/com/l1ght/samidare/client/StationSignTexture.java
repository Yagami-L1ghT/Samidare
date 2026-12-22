package com.l1ght.samidare.client;

import com.l1ght.samidare.board.StationNames;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.LinkedHashMap;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

final class StationSignTexture {
    private static final Identifier PAPER = Identifier.fromNamespaceAndPath(
            "samidare", "textures/block/tram/station_sign_paper.png");
    private static final int WIDTH = 124, HEIGHT = 52;
    private static final int CACHE_LIMIT = 128;
    private static final LinkedHashMap<Key, Identifier> TEXTURES = new LinkedHashMap<>(16, .75f, true);
    private static BufferedImage paper;
    private static int nextId;

    static void reload(ResourceManager resources) {
        var manager = Minecraft.getInstance().getTextureManager();
        TEXTURES.values().forEach(manager::release);
        TEXTURES.clear();
        paper = null;
        try (var input = resources.open(PAPER)) {
            paper = ImageIO.read(input);
        } catch (IOException exception) {
            com.mojang.logging.LogUtils.getLogger().warn("Could not load Samidare station sign paper", exception);
        }
    }

    static void draw(String text, float size, PoseStack.Pose pose, MultiBufferSource buffers, int light) {
        if (paper == null) return;
        int percent = Math.round(size * 100);
        for (boolean rear : new boolean[]{false, true}) {
            var key = new Key(text, percent, rear);
            var texture = TEXTURES.computeIfAbsent(key, StationSignTexture::create);
            var out = buffers.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(texture));
            float left = (rear ? .5f : 31.5f) / 16;
            float right = (rear ? 31.5f : .5f) / 16;
            float z = (rear ? 8.84f : 7.16f) / 16;
            int normal = rear ? 1 : -1;
            vertex(out, pose, left, 27f / 16, z, 0, 0, normal, light);
            vertex(out, pose, left, 14f / 16, z, 0, 1, normal, light);
            vertex(out, pose, right, 14f / 16, z, 1, 1, normal, light);
            vertex(out, pose, right, 27f / 16, z, 1, 0, normal, light);
        }
        while (TEXTURES.size() > CACHE_LIMIT) {
            var oldest = TEXTURES.pollFirstEntry();
            var manager = Minecraft.getInstance().getTextureManager();
            // The earlier sign may still be in the current render buffer.
            Minecraft.getInstance().execute(() -> manager.release(oldest.getValue()));
        }
    }

    private static Identifier create(Key key) {
        var image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        try {
            graphics.drawImage(paper, 0, 0, WIDTH, HEIGHT, 0, 0, WIDTH, HEIGHT, null);
            String[] fields = StationNames.fields(key.text, true);
            double scale = key.percent / 80d;
            ink(image, fields[0], 64, 13, 82, 17 * scale, 19, 0x101010);
            ink(image, fields[1], 49, 28, 28, 9 * scale, 10, 0x202020);
            ink(image, fields[2], 83, 28, 37, 8 * scale, 10, 0x282828);
            ink(image, fields[key.rear ? 4 : 3], 41, 44, 38, 11 * scale, 12, 0xFFFFFF);
            ink(image, fields[key.rear ? 3 : 4], 83, 44, 38, 11 * scale, 12, 0xFFFFFF);
        } finally {
            graphics.dispose();
        }
        var pixels = new NativeImage(WIDTH, HEIGHT, false);
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                int rgb = image.getRGB(x, y);
                pixels.setPixelABGR(x, y, 0xFF000000 | (rgb & 0xFF) << 16 | rgb & 0xFF00 | rgb >>> 16 & 0xFF);
            }
        }
        var id = Identifier.fromNamespaceAndPath("samidare", "station_sign/" + nextId++);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "samidare:StationSignTexture", pixels));
        return id;
    }

    private static void ink(BufferedImage image, String text, int centerX, int centerY, int limit,
            double height, int maxHeight, int color) {
        if (text.isBlank()) return;
        var glyphs = text.codePoints().mapToObj(SignGlyphs::stationGlyph).toList();
        int width = glyphs.stream().mapToInt(glyph -> glyph == null ? 5 : glyph.getWidth() + 2).sum();
        var mask = new BufferedImage(width, 16, BufferedImage.TYPE_INT_ARGB);
        var brush = mask.createGraphics();
        int x = 0;
        for (var glyph : glyphs) {
            if (glyph != null) brush.drawImage(glyph, x, (16 - glyph.getHeight()) / 2, null);
            x += glyph == null ? 5 : glyph.getWidth() + 2;
        }
        brush.dispose();

        double scale = Math.min(Math.min(height, maxHeight) / 16, (double) limit / width);
        int w = Math.max(1, (int)Math.round(width * scale)), h = Math.max(1, (int)Math.round(16 * scale));
        double dx = (double)width / w, dy = 16d / h;
        for (int row = 0; row < h; row++) {
            for (int col = 0; col < w; col++) {
                double coverage = coverage(mask, col * dx, row * dy, (col + 1) * dx, (row + 1) * dy);
                double alpha = Math.min(1, coverage * (color == 0xFFFFFF ? 1.8 : 1.45));
                int px = centerX - w / 2 + col, py = centerY - h / 2 + row;
                int background = image.getRGB(px, py);
                int blended = 0;
                for (int shift = 0; shift <= 16; shift += 8) {
                    int base = background >>> shift & 255, ink = color >>> shift & 255;
                    blended |= (int)Math.round(base + (ink - base) * alpha) << shift;
                }
                image.setRGB(px, py, blended);
            }
        }
    }

    private static double coverage(BufferedImage mask, double left, double top, double right, double bottom) {
        double ink = 0;
        for (int y = (int)top; y < Math.min(bottom, mask.getHeight()); y++) {
            for (int x = (int)left; x < Math.min(right, mask.getWidth()); x++) {
                if ((mask.getRGB(x, y) >>> 24) == 0) continue;
                ink += (Math.min(right, x + 1) - Math.max(left, x))
                        * (Math.min(bottom, y + 1) - Math.max(top, y));
            }
        }
        return ink / ((right - left) * (bottom - top));
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z,
            float u, float v, int normal, int light) {
        out.addVertex(pose, x, y, z).setColor(255, 255, 255, 255).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, normal);
    }

    private record Key(String text, int percent, boolean rear) {}

    private StationSignTexture() {}
}
