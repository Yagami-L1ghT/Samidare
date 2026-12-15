package com.l1ght.samidare.music;

import com.l1ght.samidare.platform.Messages;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

/** World policy is sent to the client. Local playback permission is a separate opt-out. */
public final class MusicSettings {
    private record Policy(boolean netMusic, boolean external) implements CustomPacketPayload {
        static final Type<Policy> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("samidare", "music_policy"));
        static final StreamCodec<FriendlyByteBuf, Policy> CODEC = StreamCodec.of((buf, p) -> {
            buf.writeBoolean(p.netMusic); buf.writeBoolean(p.external);
        }, buf -> new Policy(buf.readBoolean(), buf.readBoolean()));
        public Type<Policy> type() { return TYPE; }
    }
    private static final Policy DISABLED = new Policy(false, false);
    private static volatile Policy server = DISABLED, client = DISABLED;
    private static volatile boolean listen;

    private MusicSettings() {}

    public static void register(Messages bus) {
        bus.playToClient(Policy.TYPE, Policy.CODEC, (policy, context) -> client = policy);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, host) -> Messages.sendToPlayer(handler.player, server));
    }
    public static void load(MinecraftServer host) {
        server = read(host.getWorldPath(LevelResource.ROOT).resolve("serverconfig/samidare-music-server.toml"), true);
    }
    public static void loadClient() {
        client = DISABLED;
        listen = read(FabricLoader.getInstance().getConfigDir().resolve("samidare-music-client.toml"), false).external;
    }
    private static Policy read(Path file, boolean world) {
        try {
            Files.createDirectories(file.getParent());
            if (Files.notExists(file)) Files.writeString(file, (world ? "netMusic = true\n" : "") + "externalUrls = true\n");
            Properties p = new Properties();
            try (var reader = Files.newBufferedReader(file)) { p.load(reader); }
            return new Policy(flag(p, "netMusic"), flag(p, "externalUrls"));
        } catch (IOException | RuntimeException ex) {
            LogUtils.getLogger().warn("Failed to read {}; external music disabled", file, ex);
            return DISABLED;
        }
    }
    private static boolean flag(Properties p, String key) {
        return Boolean.parseBoolean(p.getProperty(key, "true").split("#", 2)[0].trim());
    }
    static boolean netMusic(Level level) { return (level.isClientSide ? client : server).netMusic; }
    public static boolean external(Level level) { return (level.isClientSide ? client : server).external; }
    public static void setClientExternal(boolean enabled) { listen=enabled; }
    public static void saveClient() {
        try { com.l1ght.samidare.platform.LocalSettings.update(FabricLoader.getInstance().getConfigDir().resolve("samidare-music-client.toml"),java.util.Map.of("externalUrls",String.valueOf(listen))); }
        catch (IOException error) { LogUtils.getLogger().warn("Could not save local playback setting",error); }
    }
    public static boolean clientExternal() { return listen; }
}
