package com.l1ght.samidare.school;

import com.google.gson.Gson;
import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.tabletop.Tabletop;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.AABB;

/** Generated from the same cell coordinates as the blockstate files. Never read client meshes on a server. */
public final class SchoolCatalog {
    public enum Mount { SOLID, FLOOR, FREE, CEILING, WALL }
    public enum Material {
        WOOD(SoundType.WOOD), METAL(SoundType.METAL), STONE(SoundType.STONE),
        CLOTH(SoundType.WOOL), GLASS(SoundType.GLASS);
        final SoundType sound;
        Material(SoundType sound) { this.sound = sound; }
    }
    public enum Action {
        NONE, CYCLE, SLIDE, SAFETY, SPEAKER, ROW, WINDOW, CURTAIN, TILE, HATCH, SCREEN,
        LIGHT, SWITCH, SENSOR, ALARM, WATER, SEATS, HOOP, LINE, BASIN, BOARD, STALL,
        FLUSH, BARS, POST, NET, SATCHEL, PARTITION;

        boolean connected() {
            return switch (this) {
                case ROW, WINDOW, TILE, SEATS, BASIN, BOARD, BARS, PARTITION -> true;
                default -> false;
            };
        }
        boolean powered() { return this == LIGHT || this == SCREEN || this == HOOP || this == SPEAKER || this == ALARM; }
    }
    public record Spec(String id, String[] names, Material material, Mount mount, Action action,
                       List<String> modes, int[][] cells, double[][][] shapes, int[][] shapeIndex, double[][][] surfaces) {
        public Spec {
            if (names.length != 4 || cells.length == 0 || shapeIndex.length != modes.size() || modes.isEmpty()
                    || (surfaces.length != 0 && surfaces.length != cells.length)) throw new IllegalArgumentException(id);
            for (int[] row : shapeIndex) {
                if (row.length != cells.length) throw new IllegalArgumentException(id);
                for (int i : row) if (i < 0 || i >= shapes.length) throw new IllegalArgumentException(id);
            }
        }
        boolean table() { return surfaces.length > 0; }
        Block make() {
            var p = com.l1ght.samidare.port.RegistryKeys.block().strength(material == Material.CLOTH ? .4f : 1.5f, 4).sound(material.sound);
            if (mount == Mount.SOLID) return new Block(p);
            if (action != Action.TILE || !id.equals("gym_stage")) p.noOcclusion().isViewBlocking((s,l,q) -> false);
            if (table() || id.equals("school_wall_hook")) p.dynamicShape();
            return new SchoolBlock(p, this);
        }
    }
    public static final Map<String, Spec> ALL;
    public static final Set<String> SURFACES;
    static final List<AABB> COLD_TAP;
    private record Appliance(String id, List<String> modes, double[][][] shapes, int[][] shapeIndex, double[][] coldTap) {}

    private static <T> T read(String file, Class<T> type) {
        try (var in = Objects.requireNonNull(SchoolCatalog.class.getResourceAsStream("/assets/samidare/" + file), file);
             var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, type);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    static {
        var catalog = new LinkedHashMap<String, Spec>();
        var tables = new LinkedHashSet<String>();
        for (Spec spec : read("school.json", Spec[].class)) {
            if (catalog.put(spec.id(), spec) != null) throw new IllegalStateException("Duplicate school block " + spec.id());
            if (spec.table()) tables.add(spec.id());
        }
        // The independent Blockbench export supplies geometry only. Retain the original
        // registration order, saved part/mode values, material and interaction policy.
        var tap = new ArrayList<AABB>();
        for (var a : read("school_appliances.json", Appliance[].class)) {
            var s = Objects.requireNonNull(catalog.get(a.id), a.id);
            if (!s.modes.equals(a.modes) || s.cells.length != 2 || s.cells[0][1] != 0 || s.cells[1][1] != 1
                    || (s.action == Action.WATER) != (a.coldTap.length > 0)) throw new IllegalArgumentException(a.id);
            catalog.put(s.id, new Spec(s.id, s.names, s.material, s.mount, s.action,
                    s.modes, s.cells, a.shapes, a.shapeIndex, s.surfaces));
            // Include hits exactly on the outer faces (AABB.contains excludes max).
            for (double[] b : a.coldTap) tap.add(new AABB(b[0],b[1],b[2],b[3],b[4],b[5]).inflate(1e-5));
        }
        COLD_TAP = List.copyOf(tap);
        ALL = Collections.unmodifiableMap(catalog);
        SURFACES = Collections.unmodifiableSet(tables);
    }
    public static void register() {
        for (Spec spec : ALL.values()) SamidareContent.registerBlock(spec.id(), spec::make, "schools");
        Tabletop.registerSchoolProps();
    }
    public static void translations(int language, BiConsumer<String,String> add) {
        ALL.forEach((id, spec) -> add.accept("block.samidare." + id, spec.names()[language]));
    }
    private SchoolCatalog() {}
}
