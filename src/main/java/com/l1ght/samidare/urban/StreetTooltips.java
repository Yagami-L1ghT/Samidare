package com.l1ght.samidare.urban;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

public final class StreetTooltips {
    private static final String PREFIX = "street.";
    private static final Map<String, List<String>> STRINGS = load();

    public static List<String> keys(String id, StreetKit.Spec spec) {
        var lines = new ArrayList<String>(3);
        if (spec.connection() != null) lines.add(PREFIX + spec.connection().type());
        if (id.equals("footbridge_stair_lower") || id.equals("footbridge_landing_half")) lines.add(PREFIX + "footbridge_access");
        if (spec.interaction() != null) {
            String action = id.startsWith("city_mark_") ? "mark_form"
                    : id.startsWith("fuel_dispenser") ? "fuel_nozzle"
                    : id.equals("fuel_price_tower_dusk") ? "fuel_price_tower_mode"
                    : id.startsWith("fuel_canopy_light") ? "light"
                    : id.equals("fuel_station_wash_bay_wash_brush") ? "wash_brush"
                    : id.startsWith("scaffold_walk_plank_hatch_") ? "hatch"
                    : "open";
            lines.add(PREFIX + action);
            if (id.equals("fuel_dispenser_block")) lines.add(PREFIX + "fuel_nozzle_display");
        }
        String mounting = mount(id, spec);
        if (mounting != null) lines.add(PREFIX + mounting);
        if (spec.wallSkin() != null) lines.add(PREFIX + "wall_skin");
        if (id.contains("_diagonal_wall") || id.contains("_diagonal_window") || id.endsWith("_diagonal_floor")) {
            lines.add(PREFIX + "diagonal_facade");
        }
        if (id.equals("garden_single_gate")) lines.add(PREFIX + "yard_gate_stack");
        if (StreetSignal.property(id) != null) {
            lines.add(PREFIX + "signal_cycle");
            lines.add("signal_wired");
        }
        if (id.startsWith("street_tree_") && spec.forms().getFirst().cells().size() > 1) lines.add("tree_prune");
        if (id.startsWith("city_mark_diagonal") || id.equals("city_mark_crosswalk_join")) lines.add("mark_edge_fit");
        if ((id.startsWith("apartment_access_deck_") || id.startsWith("apartment_parapet_balcony_"))
                && !id.endsWith("_grade")) lines.add(PREFIX + "balcony_height");
        if (lines.isEmpty()) {
            lines.add(PREFIX + (spec.full() ? "material" : spec.forms().stream().anyMatch(f -> f.cells().size() > 1)
                    ? "assembly" : "directional"));
        }
        return List.copyOf(lines);
    }

    private static String mount(String id, StreetKit.Spec spec) {
        if (id.startsWith("city_mark_")) return "spray";
        if (id.startsWith("site_scaffold_brace_")) return "brace";
        if (id.startsWith("scaffold_ladder_")) return "ladder";
        if (spec.forms().stream().anyMatch(f -> f.name().equals("wall_mount"))) {
            return spec.mount().equals("diagonal_face") ? "screen" : "wall_or_floor";
        }
        return switch (spec.mount()) {
            case "wall", "roof_access", "sash_face", "wash_wall", "porch_canopy", "wall_optional" -> "wall";
            case "wall_or_floor", "viaduct_sign" -> "wall_or_floor";
            case "ceiling", "footbridge_ceiling", "fuel_roof_ceiling" -> "ceiling";
            case "viaduct_fascia", "footbridge_nameplate" -> "bridge_side";
            case "fuel_fascia", "fuel_trim" -> "fuel_fascia";
            case "w_beam_terminal" -> "w_beam_terminal";
            case "ground" -> "ground";
            case "stair" -> "stair";
            case "edge" -> "edge";
            case "pole" -> "pole";
            case "signal_head" -> "signal_head";
            case "scaffold_face" -> "scaffold_face";
            case "scaffold_deck" -> "scaffold_deck";
            case "scaffold_tie" -> "scaffold_tie";
            case "flag", "wheel" -> "carp_pole";
            case "fuel_island_end", "fuel_island_module" -> "fuel_island";
            case "yard_gate" -> "yard_gate";
            case "ridge_aerial" -> "ridge";
            case "utility_service" -> "utility_service";
            case "utility_shaft", "utility_top" -> "utility_shaft";
            case "utility_stay", "utility_stay_ground" -> "utility_stay";
            case "diagonal_face", "curtain_awning", "curtain_corner", "ribbon_corner" -> "facade";
            default -> null;
        };
    }

    public static void addTranslations(int language, BiConsumer<String, String> add) {
        STRINGS.forEach((key, values) -> add.accept("tooltip.samidare." + PREFIX + key, values.get(language)));
    }

    private static Map<String, List<String>> load() {
        var type = new TypeToken<Map<String, List<String>>>() {}.getType();
        try (var stream = Objects.requireNonNull(StreetTooltips.class.getResourceAsStream("/assets/samidare/street_tooltips.json"));
                var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return Map.copyOf(new Gson().<Map<String, List<String>>>fromJson(reader, type));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private StreetTooltips() {}
}
