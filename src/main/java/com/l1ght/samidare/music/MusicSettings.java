package com.l1ght.samidare.music;

import net.minecraft.world.level.Level;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class MusicSettings {
    private static final ModConfigSpec SERVER;
    private static final ModConfigSpec CLIENT;
    private static final ModConfigSpec.BooleanValue NET_MUSIC;
    private static final ModConfigSpec.BooleanValue EXTERNAL;
    private static final ModConfigSpec.BooleanValue LISTEN;
    static {
        var world = new ModConfigSpec.Builder();
        NET_MUSIC = world.comment("Accept burned NetMusic discs when the optional mod is installed.").define("netMusic", true);
        EXTERNAL = world.comment("Allow public HTTP(S) audio links. Audio is fetched on the client, never the server.")
                .define("externalUrls", true);
        SERVER = world.build();
        var client = new ModConfigSpec.Builder();
        LISTEN = client.comment("Allow MP3 playback and nearby NetEase turntables (public song IDs and artwork).",
                        "Other public audio URLs always require an explicit click on that record.")
                .define("externalUrls", true);
        CLIENT = client.build();
    }

    private MusicSettings() {}

    public static void register(ModLoadingContext container) {
        container.registerConfig(ModConfig.Type.SERVER, SERVER, "samidare-music-server.toml");
        container.registerConfig(ModConfig.Type.CLIENT, CLIENT, "samidare-music-client.toml");
    }

    static boolean netMusic(Level level) {
        return SERVER.isLoaded() && NET_MUSIC.get();
    }

    public static boolean external(Level level) {
        return SERVER.isLoaded() && EXTERNAL.get();
    }

    public static void setClientExternal(boolean enabled) {
        LISTEN.set(enabled);
    }

    public static void saveClient() {
        CLIENT.save();
    }

    public static boolean clientExternal() {
        return CLIENT.isLoaded() && LISTEN.get();
    }
}
