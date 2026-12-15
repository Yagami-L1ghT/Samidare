package com.l1ght.samidare.urban;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Registered building-kit metadata and mappings from old item IDs. */
public final class StreetKit {
    public record Cell(int[] at, int mesh, double[][] boxes, double[][] collision) {
        BlockPos offset(Direction facing) {
            return UrbanParts.rotate(new BlockPos(at[0], at[1], at[2]), UrbanParts.turns(facing));
        }
    }

    public record Form(String name, List<Cell> cells) {}

    public record Connection(String type, String group, List<String> models, int variations) {}

    public record Spec(List<String> names, String tab, String defaultForm, List<Form> forms,
                       Connection connection, String mount, boolean ghost, boolean full,
                       Map<String, String> interaction, String wallSkin, String successor, double[][] outline,
                       boolean southFront) {
        public boolean cube() { return full && forms.size() == 1 && !mount.equals("directional"); }
    }

    private record Catalog(Map<String, Spec> blocks, Map<String, String> replacements) {}

    private static final Catalog CATALOG = UrbanParts.read("street_kit", Catalog.class);

    private StreetKit() {}

    public static Map<String, Spec> blocks() { return CATALOG.blocks(); }

    /** All forms a baked model can display, including the other lights on the same signal. */
    public static void forEachVisualMesh(String id, java.util.function.IntConsumer visitor) {
        var spec = blocks().get(id);
        for (var form : spec.forms()) for (var cell : form.cells()) visitor.accept(cell.mesh());
        var property = StreetSignal.property(id);
        if (property == null) return;
        for (var lamp : property.getPossibleValues()) {
            for (int i = 0; i < spec.forms().getFirst().cells().size(); i++) {
                visitor.accept(StreetSignal.mesh(property, lamp, i));
            }
        }
    }

    public static boolean legacyItem(String id) {
        var spec = blocks().get(id);
        return spec != null && spec.successor() != null;
    }

    /** Old inventory IDs resolve to their default current item, not to a purchase of the retired ID. */
    public static String currentItemForOldId(String id) {
        var spec = blocks().get(id);
        if (spec != null && spec.successor() != null) return spec.successor();
        var family = UrbanParts.family(id);
        if (family == null || family.nativeStates() != null) return null;
        var target = replacement(id + '/' + family.defaultState());
        return target == null ? null : target.startsWith("samidare:") ? target.substring("samidare:".length()) : target;
    }

    static String replacement(String legacyRecipe) { return CATALOG.replacements().get(legacyRecipe); }

    public static void translations(int language, java.util.function.BiConsumer<String, String> add) {
        blocks().forEach((id, spec) -> add.accept("block.samidare." + id, spec.names().get(language)));
    }
}
