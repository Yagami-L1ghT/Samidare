package com.l1ght.samidare.client.settings;

import com.l1ght.samidare.platform.LocalSettings;
import java.io.IOException;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

public final class ClientSettings {
    private static final java.nio.file.Path FILE=FabricLoader.getInstance().getConfigDir().resolve("samidare-client.toml");
    private static volatile boolean lod, dynamic, hints=true, preview=true;
    private static volatile int distance=64;
    static void register() {
        try {
            var values=LocalSettings.read(FILE);
            lod=Boolean.parseBoolean(values.getOrDefault("enableLod","false"));
            dynamic=Boolean.parseBoolean(values.getOrDefault("reduceDeviceDetails","false"));
            hints=Boolean.parseBoolean(values.getOrDefault("tabletopHints","true"));
            preview=Boolean.parseBoolean(values.getOrDefault("placementPreview","true"));
            distance=Math.max(32,Math.min(128,Integer.parseInt(values.getOrDefault("fullDetailDistance","64"))));
        } catch (IOException|IllegalArgumentException e) { com.mojang.logging.LogUtils.getLogger().warn("Invalid local rendering settings",e); }
    }
    public static boolean lod(){return lod;}
    public static int radius(){return distance;}
    public static boolean showHints(){return hints;}
    public static boolean preview(){return preview;}
    public static boolean dynamic(){return dynamic;}
    static void toggleDynamic(){dynamic=!dynamic;}
    static void togglePreview(){preview=!preview;}
    static void toggleLod(){lod=!lod;}
    static void toggleHints(){hints=!hints;}
    static void cycleRadius(){int r=distance;distance=r<48?48:r<64?64:r<96?96:r<128?128:32;}
    static void save(){
        try { LocalSettings.update(FILE,Map.of("enableLod",""+lod,"reduceDeviceDetails",""+dynamic,"tabletopHints",""+hints,"placementPreview",""+preview,"fullDetailDistance",""+distance)); }
        catch (IOException e) { com.mojang.logging.LogUtils.getLogger().warn("Local rendering settings could not be saved",e); }
    }
}
