package com.l1ght.samidare.music;

import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.common.ForgeConfigSpec;

public final class MusicSettings {
    private static final ForgeConfigSpec SERVER;
    private static final ForgeConfigSpec CLIENT;
    private static final ForgeConfigSpec.BooleanValue NET_MUSIC;
    private static final ForgeConfigSpec.BooleanValue EXTERNAL;
    private static final ForgeConfigSpec.BooleanValue LISTEN;
    static {
        var world = new ForgeConfigSpec.Builder();
        NET_MUSIC = world.comment("Accept burned NetMusic discs when the optional mod is installed.").define("netMusic", true);
        EXTERNAL = world.comment("Allow public HTTP(S) audio links. Audio is fetched on the client, never the server.")
                .define("externalUrls", true);
        SERVER = world.build();
        var client = new ForgeConfigSpec.Builder();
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
