package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.board.BoardStyle;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.textures.*;
import com.mojang.logging.LogUtils;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.concurrent.CompletableFuture;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Shared by world text and proofs. Small widths stay available without decoding a single tile.
 * The layout cache stores glyph numbers, never mutable atlas slots. Only the render thread owns slots. */
@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class BoardFonts {
    private static final int TILE = 32, BYTES = TILE * TILE / 2, GROUP = 128;
    private static final int SIDE = 2048, STRIDE = SIDE / TILE, SLOTS = STRIDE * STRIDE;
    private static final int MAX_READS = 8, UPLOADS = 96;
    private static final String[] PATHS = {"", "sans", "serif", "hand", "dot"};
    private static final Face[] faces = new Face[PATHS.length];
    private static final Identifier ATLAS = id("live");
    private static final ArrayDeque<Page> waiting = new ArrayDeque<>(), reading = new ArrayDeque<>();
    private static Atlas atlas;
    private static long frame;

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(Samidare.MOD_ID, "typography/" + name);
    }
    static Face face(int id) { return id > 0 && id < faces.length ? faces[id] : null; }

    static void reload(ResourceManager resources) {
        waiting.clear();
        reading.clear(); // Old futures own only their input; they can never publish to a new atlas.
        if (atlas != null) {
            Minecraft.getInstance().getTextureManager().release(ATLAS);
            atlas = null;
        }
        for (int n = 1; n < faces.length; n++) {
            faces[n] = null;
            try (var in = new DataInputStream(new BufferedInputStream(resources.open(id(PATHS[n] + "/index.bin"))))) {
                faces[n] = new Face(n, in);
            } catch (IOException | RuntimeException e) {
                LogUtils.getLogger().warn("Using game type for unavailable Samidare face {}", PATHS[n], e);
            }
        }
    }

    static final class Face {
        private final short[][] ids = new short[256][];
        private final byte[] widths;
        private final short[] slots;
        private final Page[] pages;
        final boolean dot;
        Face(int n, DataInputStream in) throws IOException {
            dot = n == BoardStyle.DOT;
            if (in.readInt() != 0x53424631) throw new IOException("Unknown board font format");
            int count = in.readUnsignedShort();
            if (count == 0 || count > 16384) throw new IOException("Bad board glyph count");
            widths = new byte[count];
            slots = new short[count];
            pages = new Page[(count + GROUP - 1) / GROUP];
            for (int i = 0; i < pages.length; i++) pages[i] = new Page(this, id(PATHS[n] + "/" + i + ".bin"), i * GROUP);
            for (int i = 0; i < count; i++) {
                int c = in.readUnsignedShort(), width = in.readUnsignedByte();
                if (width == 0 || width > 28 || index(c) >= 0) throw new IOException("Bad board glyph metrics");
                if (ids[c >> 8] == null) ids[c >> 8] = new short[256];
                ids[c >> 8][c & 255] = (short)(i + 1);
                widths[i] = (byte)width;
            }
            if (in.read() != -1) throw new IOException("Trailing board glyph data");
        }
        int index(int c) {
            if (c < 0 || c > 65535) return -1;
            var row = ids[c >> 8];
            return row == null ? -1 : row[c & 255] - 1;
        }
        float advance(int i, boolean bold) {
            // Preserve one dot between adjacent half-width figures (e.g. 10:00).
            float gap = dot && widths[i] == 14 ? .5f : 0;
            return widths[i] * (8f / 28) + gap + (bold ? .5f : 0);
        }
        boolean loading(int i) { return pages[i / GROUP].wanted.get(i % GROUP); }
        SheetGlyph glyph(int i) {
            int slot = slots[i];
            if (slot != 0) {
                atlas.used[slot] = frame;
                return atlas.glyphs[slot];
            }
            var page = pages[i / GROUP];
            if (!page.failed && (atlas == null || frame >= atlas.retry)) {
                if (page.wanted.isEmpty()) {
                    waiting.addLast(page);
                    if (reading.size() < MAX_READS) startReads();
                }
                page.wanted.set(i % GROUP);
            }
            return null;
        }
    }

    private static final class Page {
        final Face owner;
        final Identifier key;
        final int start;
        final BitSet wanted = new BitSet(GROUP);
        CompletableFuture<byte[]> task;
        boolean failed;
        Page(Face owner, Identifier key, int start) {
            this.owner = owner;
            this.key = key;
            this.start = start;
        }
        byte[] read(ResourceManager manager) {
            int bytes = Math.min(GROUP, owner.widths.length - start) * BYTES;
            try (var input = manager.open(key)) {
                var packed = input.readNBytes(bytes + 1);
                if (packed.length != bytes) throw new IOException("Invalid board glyph page size");
                return packed;
            } catch (IOException | RuntimeException e) {
                LogUtils.getLogger().warn("Falling back to game font for {}", key, e);
                return null;
            }
        }
    }

    // Only touch the GPU between frames. No file waits or texture churn while a buffer is in flight.
    @SubscribeEvent public static void beginFrame(RenderFrameEvent.Pre event) {
        frame++;
        if (reading.isEmpty() && waiting.isEmpty()) return;
        int remaining = UPLOADS;
        for (var it = reading.iterator(); it.hasNext() && remaining > 0;) {
            Page p = it.next();
            if (!p.task.isDone()) continue;
            byte[] data = p.task.getNow(null);
            if (data == null) {
                p.failed = true;
                p.wanted.clear();
            } else {
                if (atlas == null) {
                    atlas = new Atlas();
                    Minecraft.getInstance().getTextureManager().register(ATLAS, atlas);
                }
                for (int k = p.wanted.nextSetBit(0); k >= 0 && remaining > 0; k = p.wanted.nextSetBit(k + 1)) {
                    if (!atlas.put(p.owner, p.start + k, data, k * BYTES)) {
                        p.wanted.clear();
                        break;
                    }
                    p.wanted.clear(k);
                    remaining--;
                }
            }
            if (p.wanted.isEmpty()) {
                it.remove();
                p.task = null;
            }
        }
        if (!waiting.isEmpty()) startReads();
    }
    private static void startReads() {
        var resources = Minecraft.getInstance().getResourceManager();
        while (!waiting.isEmpty() && reading.size() < MAX_READS) {
            Page p = waiting.removeFirst();
            p.task = CompletableFuture.supplyAsync(() -> p.read(resources), Util.backgroundExecutor());
            reading.addLast(p);
        }
    }

    // Packed sheet coordinates are independent of the vanilla BakedGlyph interface.
    // Preserve the original baseline, italic shear and per-run bold/underline advances.
    record SheetGlyph(GlyphRenderTypes types, float u0, float u1, float v0, float v1,
                      float left, float right, float top, float bottom) {
        void render(boolean italic, float x, float y, org.joml.Matrix4f m,
                    com.mojang.blaze3d.vertex.VertexConsumer out, float r, float g, float b, float a, int light) {
            float upper = italic ? 1f - top * .25f : 0f;
            float lower = italic ? 1f - bottom * .25f : 0f;
            rect(m, out, x + left, x + right, y + top, y + bottom, upper, lower, 0, r, g, b, a, light);
        }
        void rect(org.joml.Matrix4f m, com.mojang.blaze3d.vertex.VertexConsumer out,
                  float x0, float x1, float y0, float y1, float upper, float lower, float z,
                  float r, float g, float b, float a, int light) {
            out.addVertex(m, x0 + upper, y0, z).setColor(r,g,b,a).setUv(u0,v0).setLight(light);
            out.addVertex(m, x0 + lower, y1, z).setColor(r,g,b,a).setUv(u0,v1).setLight(light);
            out.addVertex(m, x1 + lower, y1, z).setColor(r,g,b,a).setUv(u1,v1).setLight(light);
            out.addVertex(m, x1 + upper, y0, z).setColor(r,g,b,a).setUv(u1,v0).setLight(light);
        }
    }

    /** One lazy R8 sheet for all four faces. Slot zero holds solid ink for underlines. */
    private static final class Atlas extends AbstractTexture {
        final NativeImage tile = new NativeImage(NativeImage.Format.LUMINANCE, TILE, TILE, false);
        final java.nio.ByteBuffer luminance = org.lwjgl.system.MemoryUtil.memByteBuffer(tile.getPointer(), TILE * TILE);
        final GlyphRenderTypes types = GlyphRenderTypes.createForIntensityTexture(ATLAS);
        final SheetGlyph[] glyphs = new SheetGlyph[SLOTS];
        final Face[] owners = new Face[SLOTS];
        final short[] numbers = new short[SLOTS];
        final long[] used = new long[SLOTS];
        int cursor;
        long retry;
        Atlas() {
            var device = com.mojang.blaze3d.systems.RenderSystem.getDevice();
            texture = device.createTexture(() -> ATLAS.toString(), GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_TEXTURE_BINDING,
                    TextureFormat.RED8, SIDE, SIDE, 1, 1);
            textureView = device.createTextureView(texture);
            sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) luminance.put(y * TILE + x, (byte)255);
            com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, tile, 0, 0, 0, 0, TILE, TILE, 0, 0);
            glyphs[0] = new SheetGlyph(types, .005f, .01f, .005f, .01f, 0, 1, 0, 1);
        }
        boolean put(Face face, int number, byte[] data, int offset) {
            if (frame < retry) return false;
            int attempts = 0;
            do {
                if (++cursor == SLOTS) cursor = 1;
                if (++attempts >= SLOTS) {
                    retry = frame + 20; // Keep visible glyphs stable even if an entire dictionary is on screen.
                    return false;
                }
            } while (owners[cursor] != null && used[cursor] >= frame - 1);
            int x = cursor % STRIDE * TILE, y = cursor / STRIDE * TILE;
            for (int row = 0; row < TILE; row++) for (int col = 0; col < TILE; col += 2) {
                int packed = data[offset++] & 255;
                luminance.put(row * TILE + col, (byte)((packed >> 4) * 17));
                luminance.put(row * TILE + col + 1, (byte)((packed & 15) * 17));
            }
            com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, tile, 0, 0, x, y, TILE, TILE, 0, 0);
            if (owners[cursor] != null) owners[cursor].slots[numbers[cursor]] = 0;
            face.slots[number] = (short)cursor;
            owners[cursor] = face;
            numbers[cursor] = (short)number;
            used[cursor] = frame;
            float pad = face.dot ? 0 : 2 * (8f / 28);
            float inset = face.dot ? .5f : .01f;
            glyphs[cursor] = new SheetGlyph(types, (x + inset) / SIDE, (x + TILE - inset) / SIDE,
                    (y + inset) / SIDE, (y + TILE - inset) / SIDE, -pad, 8 + pad, .5f - pad, 8.5f + pad);
            return true;
        }
        @Override public void close() { tile.close(); super.close(); }
    }
    static SheetGlyph rule() { return atlas == null ? null : atlas.glyphs[0]; }
}
