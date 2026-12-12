package com.l1ght.samidare.client.music;

import com.google.gson.JsonParser;
import com.l1ght.samidare.music.MusicPlayers;
import com.l1ght.samidare.music.MusicTrack;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

final class CoverArt {
    private static final int CAPACITY = 16;
    private static final int LABEL_PIXELS = 256;
    private static final Map<String, ResourceLocation> READY = new LinkedHashMap<>(16, .75f, true);
    private static final java.util.Set<String> PENDING = new java.util.HashSet<>();
    private static final ThreadPoolExecutor WORKER = new ThreadPoolExecutor(1, 1, 20, TimeUnit.SECONDS, new ArrayBlockingQueue<>(6),
            task -> { var worker = new Thread(task, "Samidare artwork"); worker.setDaemon(true); return worker; });
    private static int world;

    private CoverArt() {}

    static ResourceLocation get(MusicTrack track) {
        var id = track == null ? null : track.netEaseSongId();
        return id == null ? null : READY.get(id);
    }

    static void request(MusicTrack track) {
        String id = track.netEaseSongId();
        if (id == null || READY.containsKey(id) || !PENDING.add(id)) return;
        var mc = Minecraft.getInstance();
        int epoch = world;
        try {
            WORKER.execute(() -> {
                int[] pixels = null;
                try { pixels = fetch(id); }
                catch (Exception ignored) { /* Unavailable cover: the disc still has its own center label. */ }
                int[] result = pixels;
                mc.execute(() -> {
                    if (world != epoch) return;
                    PENDING.remove(id);
                    if (READY.size() >= CAPACITY) {
                        var first = READY.keySet().iterator().next();
                        var texture = READY.remove(first);
                        if (texture != null) mc.getTextureManager().release(texture);
                    }
                    var location = result == null ? null : MusicPlayers.id("remote_art/netease_" + id);
                    if (location != null) {
                        var image = new NativeImage(LABEL_PIXELS, LABEL_PIXELS, false);
                        for (int y = 0; y < LABEL_PIXELS; y++) {
                            for (int x = 0; x < LABEL_PIXELS; x++) {
                                image.setPixelRGBA(x, y, result[y * LABEL_PIXELS + x]);
                            }
                        }
                        mc.getTextureManager().register(location, new DynamicTexture(image));
                    }
                    READY.put(id, location);
                });
            });
        } catch (RejectedExecutionException saturated) {
            PENDING.remove(id);
        }
    }

    static void releaseAll() {
        ++world;
        var textures = Minecraft.getInstance().getTextureManager();
        READY.values().forEach(value -> { if (value != null) textures.release(value); });
        READY.clear();
        PENDING.clear();
        WORKER.getQueue().clear();
    }

    private static int[] fetch(String id) throws IOException {
        URI detail = URI.create("https://music.163.com/api/song/detail/?ids=%5B" + id + "%5D");
        URI artwork;
        try (var in = MediaHttp.open(detail, 64 * 1024)) {
            var song = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonArray("songs").get(0).getAsJsonObject();
            artwork = MusicTrack.webUri(song.getAsJsonObject("album").get("picUrl").getAsString()).orElseThrow();
            String host = artwork.getHost().toLowerCase(java.util.Locale.ROOT);
            if (!(host.endsWith(".music.126.net") || host.endsWith(".music.163.com"))) {
                throw new IOException("Unrecognized artwork host");
            }
            // Album originals can be 3000px across. Ask the service for its
            // public thumbnail before applying the decoder's size cap.
            if (host.endsWith(".music.126.net") && artwork.getRawQuery() == null) {
                artwork = URI.create(artwork.toASCIIString() + "?param=256y256");
            }
        }
        try (var input = MediaHttp.open(artwork, 1024 * 1024); var memory = new MemoryCacheImageInputStream(input)) {
            var readers = ImageIO.getImageReaders(memory);
            if (!readers.hasNext()) throw new IOException("Unreadable artwork");
            var reader = readers.next();
            try {
                reader.setInput(memory, true, true);
                if (reader.getWidth(0) > 1024 || reader.getHeight(0) > 1024) throw new IOException("Oversized artwork");
                BufferedImage image = reader.read(0);
                // Crop a centred square before sampling so rectangular artwork is not squeezed.
                int size = Math.min(image.getWidth(), image.getHeight());
                int left = (image.getWidth() - size) / 2, top = (image.getHeight() - size) / 2;
                // Cut out the paper circle in texture space. This preserves the cover's
                // Cartesian coordinates, including at the spindle and across the rim.
                int[] pixels = new int[LABEL_PIXELS * LABEL_PIXELS];
                for (int y = 0; y < LABEL_PIXELS; y++) {
                    for (int x = 0; x < LABEL_PIXELS; x++) {
                        int dx = 2 * x + 1 - LABEL_PIXELS, dy = 2 * y + 1 - LABEL_PIXELS;
                        if (dx * dx + dy * dy > LABEL_PIXELS * LABEL_PIXELS) continue;
                        int rgb = image.getRGB(left + (2 * x + 1) * size / (2 * LABEL_PIXELS),
                                top + (2 * y + 1) * size / (2 * LABEL_PIXELS));
                        // NativeImage expects ABGR, not BufferedImage's ARGB.
                        pixels[y * LABEL_PIXELS + x] = 0xff000000 | (rgb & 0xff00)
                                | ((rgb >>> 16) & 0xff) | ((rgb & 0xff) << 16);
                    }
                }
                return pixels;
            } finally {
                reader.dispose();
            }
        }
    }
}
