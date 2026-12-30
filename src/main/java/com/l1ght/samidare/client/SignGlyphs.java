package com.l1ght.samidare.client;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import java.util.zip.ZipInputStream;

final class SignGlyphs {
    private static final RenderType SURFACE = net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(Identifier.withDefaultNamespace("textures/misc/white.png"));
    private static final float DEPTH = 1.15f / 16;
    private static volatile GlyphPages masks = new GlyphPages();
    private static final Map<Integer, Mesh> MESHES = new LinkedHashMap<>(128, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Integer, Mesh> entry) { return size() > 1024; }
    };

    static void reload(ResourceManager resources) {
        var result = new GlyphPages();
        try {
            readHex(resources, result);
            readBitmap(resources, result);
        } catch (IOException exception) {
            com.mojang.logging.LogUtils.getLogger().warn("Could not load Minecraft glyphs for Samidare shop signs", exception);
        }
        if (result.get('?') == null) result.put('?', 3, 5, new int[]{7, 1, 3, 0, 2});
        masks = result;
        MESHES.clear();
    }

    private static void readHex(ResourceManager resources, GlyphPages result) throws IOException {
        var resource = resources.getResource(Identifier.withDefaultNamespace("font/unifont.zip"));
        if (resource.isEmpty()) return;
        try (var zip = new ZipInputStream(resource.get().open())) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (!entry.getName().endsWith(".hex")) continue;
                var reader = new BufferedReader(new InputStreamReader(zip, StandardCharsets.US_ASCII));
                int[] rows = new int[16];
                for (String line; (line = reader.readLine()) != null;) {
                    int separator = line.indexOf(':');
                    if (separator < 4) continue;
                    int length = line.length() - (separator + 1);
                    int stride = length / 16;
                    if (length % 16 != 0 || stride < 2 || stride > 8) continue;
                    for (int y = 0; y < rows.length; y++) {
                        rows[y] = Integer.parseUnsignedInt(line, separator + 1 + y * stride, separator + 1 + (y + 1) * stride, 16);
                    }
                    result.put(Integer.parseInt(line, 0, separator, 16), stride * 4, 16, rows);
                }
            }
        }
    }

    private static void readBitmap(ResourceManager resources, GlyphPages result) throws IOException {
        var config = Identifier.withDefaultNamespace("font/include/default.json");
        try (var reader = resources.openAsReader(config)) {
            for (var entry : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("providers")) {
                var provider = entry.getAsJsonObject();
                if (!provider.get("type").getAsString().equals("bitmap")) continue;
                var id = Identifier.parse(provider.get("file").getAsString()).withPrefix("textures/");
                var chars = provider.getAsJsonArray("chars");
                if (chars.isEmpty()) continue;
                try (var stream = resources.open(id); var image = NativeImage.read(stream)) {
                    int columns = chars.get(0).getAsString().codePointCount(0, chars.get(0).getAsString().length());
                    if (columns == 0) continue;
                    int width = image.getWidth() / columns, height = image.getHeight() / chars.size();
                    if (width < 1 || width > 32 || height < 1 || height > 32) continue;
                    for (int row = 0; row < chars.size(); row++) {
                        int[] characters = chars.get(row).getAsString().codePoints().toArray();
                        for (int col = 0; col < Math.min(columns, characters.length); col++) {
                            if (characters[col] == 0) continue;
                            int[] rows = new int[height];
                            for (int y = 0; y < height; y++) {
                                for (int x = 0; x < width; x++) {
                                    if ((image.getPixel(col * width + x, row * height + y) >>> 24) >= 128)
                                        rows[y] |= 1 << (width - 1 - x);
                                }
                            }
                            result.put(characters[col], width, height, rows);
                        }
                    }
                }
            }
        }
    }

    enum Finish { PAINT, GLOW, PROOF }

    static void draw(int codepoint, float x, float size, float slot, Finish finish, int light,
            PoseStack.Pose pose, MultiBufferSource buffers) {
        Mesh mesh = MESHES.computeIfAbsent(codepoint, SignGlyphs::mesh);
        if (mesh.faces.isEmpty()) return;
        float scale = Math.min(slot * size / mesh.width, slot * size / mesh.height);
        float left = x + (slot - mesh.width * scale) / 2;
        float top = (slot - mesh.height * scale) / 2;
        // A straight-on paper proof needs only the front strips: no side/back geometry or GUI item lighting.
        boolean proof = finish == Finish.PROOF;
        var out = buffers.getBuffer(proof ? net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads() : SURFACE);
        for (Face face : mesh.faces) {
            if (proof) {
                if (face.nz == -1) {
                    for (int i = 0; i < face.points.length; i += 3) {
                        out.addVertex(pose, left + face.points[i] * scale, top + face.points[i+1] * scale, 0).setColor(0xFFFFFDF5);
                    }
                }
                continue;
            }
            float tone = face.nz == -1 ? 1 : face.ny == -1 ? .81f : face.ny == 1 ? .52f : .66f;
            int rgb = (int) (tone * 255);
            int packed = finish == Finish.GLOW && face.nz == -1 ? LightCoordsUtil.FULL_BRIGHT : light;
            for (int i = 0; i < face.points.length; i += 3) {
                out.addVertex(pose, left + face.points[i] * scale, top + face.points[i+1] * scale, -.002f - face.points[i+2] * DEPTH)
                        .setColor(rgb, rgb, rgb, 255).setUv(.5f, .5f).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(packed).setNormal(pose, face.nx, face.ny, face.nz);
            }
        }
    }

    private static Mesh mesh(int codepoint) {
        Mask mask = masks.lookup(codepoint);
        if (mask == null) return new Mesh(1, 1, List.of());
        int left = mask.width, right = -1, top = mask.height, bottom = -1;
        for (int y = 0; y < mask.height; y++) {
            for (int x = 0; x < mask.width; x++) {
                if (!mask.filled(x, y)) continue;
                left = Math.min(left, x); right = Math.max(right, x);
                top = Math.min(top, y); bottom = Math.max(bottom, y);
            }
        }
        List<Face> faces = new ArrayList<>();
        for (int row = top; row <= bottom; row++) {
            for (int col = left; col <= right; col++) {
                if (!mask.filled(col, row)) continue;
                int x = col-left, y = row-top, r = x+1, b = y+1;
                if (!mask.filled(col-1, row)) {
                    int end = col + 1;
                    while (mask.filled(end, row)) end++;
                    int edge = end-left;
                    faces.add(new Face(0,0,-1,x,y,1, x,b,1, edge,b,1, edge,y,1));
                    faces.add(new Face(0,0,1,x,y,0, edge,y,0, edge,b,0, x,b,0));
                    faces.add(new Face(-1,0,0,x,y,0, x,b,0, x,b,1, x,y,1));
                }
                if (!mask.filled(col+1,row)) faces.add(new Face(1,0,0,r,y,1, r,b,1, r,b,0, r,y,0));
                if (!mask.filled(col,row-1)) faces.add(new Face(0,-1,0,x,y,0, x,y,1, r,y,1, r,y,0));
                if (!mask.filled(col,row+1)) faces.add(new Face(0,1,0,x,b,1, x,b,0, r,b,0, r,b,1));
            }
        }
        return new Mesh(right-left+1, bottom-top+1, List.copyOf(faces));
    }

    // Reload-local, no strong references to the old atlas. Each occupied page indexes
    // 256 Unicode scalars. Store exact row bits, including 24/32-bit resource-pack glyphs.
    private static final class GlyphPages {
        private static final int SHIFT = 15;
        private static final int SIZE = 1 << SHIFT;
        private final int[][] pages = new int[(Character.MAX_CODE_POINT + 1) >>> 8][];
        private final ArrayList<byte[]> data = new ArrayList<>();
        private int cursor = SIZE;

        void put(int cp, int width, int height, int[] rows) {
            if (!Character.isValidCodePoint(cp)) return;
            int bytes = (width + 7) / 8;
            if (cursor + 2 + height * bytes > SIZE) {
                data.add(new byte[SIZE]);
                cursor = 0;
            }
            int page = cp >>> 8;
            if (pages[page] == null) pages[page] = new int[256];
            int chunk = data.size() - 1;
            pages[page][cp & 255] = (chunk << SHIFT) + cursor + 1;
            byte[] block = data.get(chunk);
            block[cursor++] = (byte) width;
            block[cursor++] = (byte) height;
            for (int y = 0; y < height; y++) {
                for (int i = 0; i < bytes; i++) block[cursor++] = (byte)(rows[y] >>> (8 * i));
            }
        }

        Mask lookup(int cp) {
            Mask found = get(cp);
            return found != null ? found : get('?');
        }

        Mask get(int cp) {
            if (!Character.isValidCodePoint(cp)) return null;
            int[] page = pages[cp >>> 8];
            if (page == null || page[cp & 255] == 0) return null;
            int index = page[cp & 255] - 1;
            byte[] block = data.get(index >>> SHIFT);
            int offset = index & (SIZE - 1);
            int width = block[offset++], height = block[offset++];
            int bytes = (width + 7) / 8;
            int[] rows = new int[height];
            for (int y = 0; y < height; y++) {
                for (int i = 0; i < bytes; i++) rows[y] |= (block[offset++] & 255) << (8 * i);
            }
            return new Mask(width, height, rows);
        }
    }

    private record Mask(int width, int height, int[] rows) {
        boolean filled(int x, int y) {
            return x >= 0 && x < width && y >= 0 && y < height && ((rows[y] >>> (width - 1 - x)) & 1) == 1;
        }
    }

    static java.awt.image.BufferedImage stationGlyph(int codepoint) {
        Mask mask = masks.lookup(codepoint);
        if (mask == null || Character.isWhitespace(codepoint)) return null;
        int minX = mask.width, maxX = -1, minY = mask.height, maxY = -1;
        for (int y = 0; y < mask.height; y++) {
            for (int x = 0; x < mask.width; x++) {
                if (!mask.filled(x, y)) continue;
                minX = Math.min(x, minX);
                maxX = Math.max(x, maxX);
                minY = Math.min(y, minY);
                maxY = Math.max(y, maxY);
            }
        }
        if (maxX < minX) return null;
        var image = new java.awt.image.BufferedImage(maxX - minX + 1, maxY - minY + 1,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                if (mask.filled(x, y)) image.setRGB(x - minX, y - minY, 0xFFFFFFFF);
            }
        }
        return image;
    }

    private record Mesh(int width, int height, List<Face> faces) {}
    private record Face(float nx, float ny, float nz, float... points) {}
    private SignGlyphs() {}
}
