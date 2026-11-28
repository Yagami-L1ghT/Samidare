package com.l1ght.samidare.screen;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import javax.imageio.ImageIO;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

public final class ScreenImages {
    public static final int LIMIT = 2 * 1024 * 1024, MAX_SIDE = 8192;

    public static String hash(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static boolean valid(byte[] data) {
        if (data.length < 8 || data.length > LIMIT) return false;
        boolean png = (data[0] & 255) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G';
        boolean jpeg = (data[0] & 255) == 0xFF && (data[1] & 255) == 0xD8 && (data[2] & 255) == 0xFF;
        if (!png && !jpeg) return false;
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) return false;
            var reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                return width > 0 && height > 0 && width <= MAX_SIDE && height <= MAX_SIDE;
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            return false;
        }
    }

    public static Path file(MinecraftServer server, String hash) {
        return server.getWorldPath(LevelResource.ROOT).resolve("samidare_screens").resolve(hash + ".img");
    }

    public static boolean exists(MinecraftServer server, String hash) {
        return hash.isEmpty() || ScreenBlockEntity.preset(hash) >= 0 || Files.isRegularFile(file(server, hash));
    }

    public static void save(MinecraftServer server, String hash, byte[] data) throws IOException {
        Path path = file(server, hash);
        if (Files.isRegularFile(path)) return;
        Files.createDirectories(path.getParent());
        Path temp = path.resolveSibling(hash + ".tmp");
        Files.write(temp, data);
        Files.move(temp, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    public static byte[] load(MinecraftServer server, String hash) {
        try {
            return Files.readAllBytes(file(server, hash));
        } catch (IOException exception) {
            return null;
        }
    }

    private ScreenImages() {}
}
