package com.l1ght.samidare.client.settings;

import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.common.ForgeConfigSpec;

/** Personal rendering and interface preferences only. Never contains world rules. */
public final class ClientSettings {
    private static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.BooleanValue LOD;
    private static final ForgeConfigSpec.IntValue DISTANCE;
    private static final ForgeConfigSpec.BooleanValue DYNAMIC;
    private static final ForgeConfigSpec.BooleanValue HINTS;
    private static final ForgeConfigSpec.BooleanValue PREVIEW;
    static {
        var b = new ForgeConfigSpec.Builder();
        b.push("sra");
        LOD = b.comment("Simplify distant street trees, bridge hardware, shrine tiles, platform studs and net fittings. Never changes collision or saved blocks.")
                .define("enableLod", false);
        DISTANCE = b.comment("Full detail radius in blocks. An extra 8-block margin prevents oscillation.")
                .defineInRange("fullDetailDistance", 64, 32, 128);
        DYNAMIC = b.comment("Simplify optional distant device details, independent of terrain LOD. Never pauses animations or sound.")
                .define("reduceDeviceDetails", false);
        b.pop();
        HINTS = b.comment("Show tabletop interaction instructions in tooltips. Role labels stay visible.")
                .define("tabletopHints", true);
        PREVIEW = b.comment("Show previews for Samidare tabletop items, multi-block structures and painted court lines.")
                .define("placementPreview", true);
        SPEC = b.build();
    }

    private ClientSettings() {}
    static void register(ModLoadingContext container) {
        container.registerConfig(ModConfig.Type.CLIENT, SPEC, "samidare-client.toml");
    }
    public static boolean lod() { return SPEC.isLoaded() && LOD.get(); }
    public static int radius() { return SPEC.isLoaded() ? DISTANCE.get() : 64; }
    public static boolean showHints() { return !SPEC.isLoaded() || HINTS.get(); }
    public static boolean preview() { return SPEC.isLoaded() && PREVIEW.get(); }
    public static boolean dynamic() { return SPEC.isLoaded() && DYNAMIC.get(); }
    static void toggleDynamic() { DYNAMIC.set(!dynamic()); }
    static void togglePreview() { PREVIEW.set(!preview()); }
    static void toggleLod() { LOD.set(!lod()); }
    static void toggleHints() { HINTS.set(!showHints()); }
    static void cycleRadius() {
        int r = radius();
        DISTANCE.set(r < 48 ? 48 : r < 64 ? 64 : r < 96 ? 96 : r < 128 ? 128 : 32);
    }
    static void save() { SPEC.save(); }
}
