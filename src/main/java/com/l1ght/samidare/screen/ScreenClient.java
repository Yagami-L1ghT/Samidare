package com.l1ght.samidare.screen;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import com.l1ght.samidare.platform.Messages;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

public final class ScreenClient {
    public record Key(String hash, int precision, int fit, int w, int h) {}

    private static final int DATA_BYTES = 32 * 1024 * 1024, TEXTURE_BYTES = 96 * 1024 * 1024;
    private static final int MAX_SIDE = 4096, MAX_PIXELS = 4 * 1024 * 1024, MAX_BUILDING = 2;
    private record Texture(ResourceLocation id, int bytes) {}
    private static final LinkedHashMap<String, byte[]> DATA = new LinkedHashMap<>(16, .75f, true);
    private static final LinkedHashMap<String, byte[][]> PARTS = new LinkedHashMap<>();
    private static final LinkedHashMap<String, Long> REQUESTED = new LinkedHashMap<>();
    private static final LinkedHashMap<Key, Texture> TEXTURES = new LinkedHashMap<>(16, .75f, true);
    private static final Set<Key> BUILDING = new HashSet<>();
    private static final LinkedHashMap<Key, Long> FAILED = new LinkedHashMap<>();
    private static int nextId, dataBytes, textureBytes;

    public static void open(ScreenPackets.Open payload) {
        Minecraft.getInstance().setScreen(new Editor(payload));
    }

    static void receive(ScreenPackets.Chunk chunk) {
        int total = -chunk.total();
        if (total <= 0 || total > ScreenImages.LIMIT || !ScreenBlockEntity.validImage(chunk.hash()) || DATA.containsKey(chunk.hash())) return;
        int count = (total + ScreenPackets.DOWN_CHUNK - 1) / ScreenPackets.DOWN_CHUNK;
        if (chunk.index() < 0 || chunk.index() >= count
                || chunk.data().length != Math.min(ScreenPackets.DOWN_CHUNK, total - chunk.index() * ScreenPackets.DOWN_CHUNK)) return;
        byte[][] parts = PARTS.computeIfAbsent(chunk.hash(), key -> new byte[count][]);
        while (PARTS.size() > 16) PARTS.remove(PARTS.keySet().iterator().next());
        if (parts.length != count) return;
        parts[chunk.index()] = chunk.data();
        for (byte[] part : parts) if (part == null) return;
        byte[] data = new byte[total];
        int offset = 0;
        for (byte[] part : parts) {
            if (offset + part.length > total) {
                PARTS.remove(chunk.hash());
                return;
            }
            System.arraycopy(part, 0, data, offset, part.length);
            offset += part.length;
        }
        PARTS.remove(chunk.hash());
        if (offset == total && ScreenImages.hash(data).equals(chunk.hash())) store(chunk.hash(), data);
    }

    private static void store(String hash, byte[] data) {
        byte[] old = DATA.put(hash, data);
        dataBytes += data.length - (old == null ? 0 : old.length);
        while (dataBytes > DATA_BYTES) dataBytes -= DATA.remove(DATA.keySet().iterator().next()).length;
    }

    public static ResourceLocation texture(Key key) {
        Texture texture = TEXTURES.get(key);
        if (texture != null) return texture.id();
        if (key.w() <= 0 || key.h() <= 0 || (long) key.w() * key.h() > ScreenBlock.MAX_CELLS
                || BUILDING.contains(key) || BUILDING.size() >= MAX_BUILDING
                || FAILED.getOrDefault(key, 0L) > Util.getMillis()) return null;
        byte[] data = DATA.get(key.hash());
        if (data == null && ScreenBlockEntity.preset(key.hash()) >= 0) {
            var resource = Minecraft.getInstance().getResourceManager().getResource(
                    new ResourceLocation("samidare", "textures/screen/" + key.hash() + ".png"));
            if (resource.isEmpty()) return null;
            try (var in = resource.get().open()) {
                data = in.readAllBytes();
            } catch (IOException exception) {
                failed(key);
                return null;
            }
            store(key.hash(), data);
        }
        if (data == null) {
            long now = Util.getMillis();
            Long last = REQUESTED.get(key.hash());
            if (last == null || now - last > 30000) {
                REQUESTED.put(key.hash(), now);
                while (REQUESTED.size() > 96) REQUESTED.remove(REQUESTED.keySet().iterator().next());
                Messages.sendToServer(new ScreenPackets.Request(key.hash()));
            }
            return null;
        }
        BUILDING.add(key);
        byte[] bytes = data;
        Util.backgroundExecutor().execute(() -> {
            NativeImage composed;
            try {
                composed = compose(bytes, key);
            } catch (RuntimeException exception) {
                composed = null;
            }
            NativeImage image = composed;
            Minecraft.getInstance().execute(() -> {
                BUILDING.remove(key);
                if (image == null) {
                    failed(key);
                    return;
                }
                var id = new ResourceLocation("samidare", "screen/" + nextId++);
                // DynamicTexture retains a CPU copy as well as the GL allocation.
                int cost = image.getWidth() * image.getHeight() * 8;
                Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
                TEXTURES.put(key, new Texture(id, cost));
                textureBytes += cost;
                while (textureBytes > TEXTURE_BYTES) {
                    var oldest = TEXTURES.remove(TEXTURES.keySet().iterator().next());
                    textureBytes -= oldest.bytes();
                    Minecraft.getInstance().tell(() -> Minecraft.getInstance().getTextureManager().release(oldest.id()));
                }
            });
        });
        return null;
    }

    private static void failed(Key key) {
        FAILED.put(key, Util.getMillis() + 30_000);
        while (FAILED.size() > 128) FAILED.remove(FAILED.keySet().iterator().next());
    }

    private static NativeImage compose(byte[] data, Key key) {
        if (!ScreenImages.valid(data)) return null;
        int precision = Math.max(1, Math.min(key.precision(), Math.min(MAX_SIDE / Math.max(key.w(), key.h()),
                (int) Math.sqrt((double) MAX_PIXELS / (key.w() * key.h())))));
        int cw = key.w() * precision, ch = key.h() * precision;
        BufferedImage source;
        try (var input = new javax.imageio.stream.MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) return null;
            var reader = readers.next();
            try {
                reader.setInput(input, true, true);
                var param = reader.getDefaultReadParam();
                int sw = reader.getWidth(0), sh = reader.getHeight(0);
                int step = Math.max(1, (int) Math.ceil(Math.sqrt((double) sw * sh / MAX_PIXELS)));
                param.setSourceSubsampling(step, step, 0, 0);
                source = reader.read(0, param);
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            return null;
        }
        if (source == null) return null;
        int iw = source.getWidth(), ih = source.getHeight();
        int dw = cw, dh = ch;
        if (key.fit() > 0) {
            double scale = key.fit() == 1 ? Math.max((double) cw / iw, (double) ch / ih) : Math.min((double) cw / iw, (double) ch / ih);
            dw = Math.max(1, (int) Math.round(iw * scale));
            dh = Math.max(1, (int) Math.round(ih * scale));
        }
        var canvas = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_RGB);
        var graphics = canvas.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(source, (cw - dw) / 2, (ch - dh) / 2, dw, dh, null);
        } finally {
            graphics.dispose();
        }
        var pixels = new NativeImage(cw, ch, false);
        for (int y = 0; y < ch; y++) {
            for (int x = 0; x < cw; x++) {
                int rgb = canvas.getRGB(x, y);
                pixels.setPixelRGBA(x, y, 0xFF000000 | (rgb & 0xFF) << 16 | rgb & 0xFF00 | rgb >>> 16 & 0xFF);
            }
        }
        return pixels;
    }

    private static void upload(byte[] data, String hash) {
        store(hash, data);
        int count = (data.length + ScreenPackets.UP_CHUNK - 1) / ScreenPackets.UP_CHUNK;
        for (int i = 0; i < count; i++) {
            int offset = i * ScreenPackets.UP_CHUNK;
            byte[] part = java.util.Arrays.copyOfRange(data, offset, Math.min(data.length, offset + ScreenPackets.UP_CHUNK));
            Messages.sendToServer(new ScreenPackets.Chunk(hash, data.length, i, part));
        }
    }

    private static final class Editor extends Screen {
        private final ScreenPackets.Open payload;
        private String image;
        private int precision, fit;
        private boolean lit;
        private EditBox path;
        private Component status = Component.empty();

        private Editor(ScreenPackets.Open payload) {
            super(Component.translatable("screen.samidare.screen"));
            this.payload = payload;
            image = payload.image();
            precision = payload.precision();
            fit = payload.fit();
            lit = payload.lit();
        }

        @Override
        protected void init() {
            int panel = Math.min(312, width - 24);
            int left = (width - panel) / 2, top = top(), half = panel / 2 - 4;
            String old = path == null ? "" : path.getValue();
            path = new EditBox(font, left, top, panel - 84, 20, Component.empty());
            path.setMaxLength(1024);
            path.setValue(old);
            addRenderableWidget(path);
            addRenderableWidget(Button.builder(Component.translatable("screen.samidare.screen.browse"), button -> browse())
                    .bounds(left + panel - 80, top, 80, 20).build());
            addRenderableWidget(Button.builder(precisionLabel(), button -> {
                int index = 0;
                while (ScreenBlockEntity.PRECISIONS[index] != precision) index++;
                precision = ScreenBlockEntity.PRECISIONS[(index + 1) % ScreenBlockEntity.PRECISIONS.length];
                button.setMessage(precisionLabel());
            }).bounds(left, top + 26, half, 20).build());
            addRenderableWidget(Button.builder(glowLabel(), button -> {
                lit = !lit;
                button.setMessage(glowLabel());
            }).bounds(left + panel - half, top + 26, half, 20).build());
            addRenderableWidget(Button.builder(fitLabel(), button -> {
                fit = (fit + 1) % 3;
                button.setMessage(fitLabel());
            }).bounds(left, top + 50, half, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("screen.samidare.screen.clear"), button -> {
                image = "";
                path.setValue("");
                status = Component.translatable("screen.samidare.screen.cleared");
            }).bounds(left + panel - half, top + 50, half, 20).build());
            addRenderableWidget(Button.builder(presetLabel(), button -> {
                int next = (ScreenBlockEntity.preset(image) + 1) % ScreenBlockEntity.PRESETS;
                image = "preset_" + next;
                path.setValue("");
                status = Component.empty();
                button.setMessage(presetLabel());
            }).bounds(left, top + 74, panel, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> done())
                    .bounds(left, top + 124, half, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                    .bounds(left + panel - half, top + 124, half, 20).build());
        }

        private void browse() {
            Thread thread = new Thread(() -> {
                String file;
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    PointerBuffer filters = stack.mallocPointer(3);
                    filters.put(stack.UTF8("*.png")).put(stack.UTF8("*.jpg")).put(stack.UTF8("*.jpeg")).flip();
                    file = TinyFileDialogs.tinyfd_openFileDialog(title.getString(), "", filters, "PNG / JPEG", false);
                }
                if (file != null) Minecraft.getInstance().execute(() -> path.setValue(file));
            }, "Samidare screen picker");
            thread.setDaemon(true);
            thread.start();
        }

        private void done() {
            String file = path.getValue().trim();
            if (!file.isEmpty()) {
                byte[] data;
                try {
                    Path source = Path.of(file);
                    if (Files.size(source) > ScreenImages.LIMIT) {
                        status = Component.translatable("screen.samidare.screen.too_large");
                        return;
                    }
                    data = Files.readAllBytes(source);
                } catch (IOException | RuntimeException exception) {
                    status = Component.translatable("screen.samidare.screen.bad_image");
                    return;
                }
                if (!ScreenImages.valid(data)) {
                    status = Component.translatable("screen.samidare.screen.bad_image");
                    return;
                }
                image = ScreenImages.hash(data);
                upload(data, image);
            }
            Messages.sendToServer(new ScreenPackets.Apply(payload.pos(), image, precision, fit, lit));
            onClose();
        }

        private Component presetLabel() {
            int preset = ScreenBlockEntity.preset(image);
            return Component.translatable("screen.samidare.screen.preset", preset < 0 ? "-" : String.valueOf(preset + 1));
        }

        private Component precisionLabel() {
            return Component.translatable("screen.samidare.screen.precision", precision);
        }

        private Component glowLabel() {
            return Component.translatable(lit ? "screen.samidare.board.glow_on" : "screen.samidare.board.glow_off");
        }

        private Component fitLabel() {
            return Component.translatable("screen.samidare.screen.fit." + fit);
        }

        private int top() {
            return Math.max(18, (height - 144) / 2);
        }

        @Override
        public boolean isPauseScreen() { return false; }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            super.render(graphics, mouseX, mouseY, partialTick);
            int top = top();
            graphics.drawCenteredString(font, title, width / 2, top - 14, 0xFFFFFF);
            graphics.drawCenteredString(font, payload.complete()
                    ? Component.translatable("screen.samidare.screen.size", payload.width(), payload.height())
                    : Component.translatable("screen.samidare.screen.incomplete"), width / 2, top + 100, payload.complete() ? 0xA0A0A0 : 0xFF5555);
            graphics.drawCenteredString(font, status, width / 2, top + 112, 0xFFAA55);
        }
    }

    private ScreenClient() {}
}
