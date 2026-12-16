package com.l1ght.samidare.school;

import com.google.gson.Gson;
import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.tabletop.Tabletop;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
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
        FLUSH, BARS, POST, NET, SATCHEL;

        boolean connected() {
            return switch (this) {
                case ROW, WINDOW, TILE, SEATS, BASIN, BOARD, BARS -> true;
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
            var p = BlockBehaviour.Properties.of().strength(material == Material.CLOTH ? .4f : 1.5f, 4).sound(material.sound);
            if (mount == Mount.SOLID) return new Block(p);
            if (action != Action.TILE || !id.equals("gym_stage")) p.noOcclusion().isViewBlocking((s,l,q) -> false);
            if (table()) p.dynamicShape();
            if (action == Action.LIGHT || action == Action.SENSOR)
                p.lightLevel(s -> ((SchoolBlock)s.getBlock()).mode(s) == 0 ? 0 : 15);
            return new SchoolBlock(p, this);
        }
    }
    public static final Map<String, Spec> ALL;
    public static final Set<String> SURFACES;
    static {
        var catalog = new LinkedHashMap<String, Spec>();
        var tables = new LinkedHashSet<String>();
        try (var in = Objects.requireNonNull(SchoolCatalog.class.getResourceAsStream("/assets/samidare/school.json"));
             var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            for (Spec spec : new Gson().fromJson(reader, Spec[].class)) {
                if (catalog.put(spec.id(), spec) != null) throw new IllegalStateException("Duplicate school block " + spec.id());
                if (spec.table()) tables.add(spec.id());
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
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
