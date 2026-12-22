package com.l1ght.samidare.home;

import com.google.gson.Gson;
import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.tabletop.Tabletop;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.BiConsumer;

/** Immutable, server-safe export. No model JSON, meshes or texture data retained at runtime. */
public final class HomeCatalog {
    public record Mode(String key, int[][] cells) {}

    public record Spec(
            String id,
            String[] names,
            String tab,
            String mount,
            String material,
            boolean table,
            boolean device,
            double[][][] shapes,
            Mode[] modes) {
        public boolean memory() {
            return switch (id) {
                case "door_contact",
                                "moving_carton",
                                "waste_sorting_unit",
                                "microwave_oven",
                                "game_console",
                                "water_heater",
                                "bath_controller",
                                "robot_vacuum" ->
                        true;
                default -> false;
            };
        }

        Block make() {
            var sound =
                    switch (material) {
                        case "wood" -> SoundType.WOOD;
                        case "cloth" -> SoundType.WOOL;
                        default -> SoundType.METAL;
                    };
            var p =
                    com.l1ght.samidare.port.RegistryKeys.block()
                            .strength(sound == SoundType.WOOL ? .4f : 1.35f, 4)
                            .sound(sound);
            if (!mount.equals("solid") && !HomeBlock.floor(id)) p.noOcclusion().isViewBlocking((s, l, q) -> false);
            if (table || device || Joinery.shaped(id) || Escalator.part(id)) p.dynamicShape();
            return memory() ? new HomeMemory.Appliance(p, this) : new HomeBlock(p, this);
        }
    }

    public static final Map<String, Spec> ALL;

    static {
        var blocks = new LinkedHashMap<String, Spec>();
        try (var in =
                        Objects.requireNonNull(
                                HomeCatalog.class.getResourceAsStream(
                                        "/assets/samidare/home.json"));
                var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            for (var spec : new Gson().fromJson(reader, Spec[].class)) {
                if (spec.names.length != 4
                        || spec.modes.length == 0
                        || blocks.put(spec.id, spec) != null)
                    throw new IllegalArgumentException(spec.id);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        ALL = Collections.unmodifiableMap(blocks);
    }

    public static void register() {
        for (var spec : ALL.values()) SamidareContent.registerBlock(spec.id, spec::make, spec.tab);
        Tabletop.registerHomeProps();
    }

    public static Block[] memoryBlocks() {
        return ALL.values().stream()
                .filter(Spec::memory)
                .map(s -> SamidareContent.BLOCKS_BY_ID.get(s.id).get())
                .toArray(Block[]::new);
    }

    public static void translations(int language, BiConsumer<String, String> add) {
        ALL.forEach((id, spec) -> add.accept("block.samidare." + id, spec.names[language]));
        try (var in =
                        Objects.requireNonNull(
                                HomeCatalog.class.getResourceAsStream(
                                        "/assets/samidare/home_messages.json"));
                var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            com.google.gson.JsonParser.parseReader(reader)
                    .getAsJsonObject()
                    .entrySet()
                    .forEach(
                            e ->
                                    add.accept(
                                            "home.samidare." + e.getKey(),
                                            e.getValue()
                                                    .getAsJsonArray()
                                                    .get(language)
                                                    .getAsString()));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private HomeCatalog() {}
}
