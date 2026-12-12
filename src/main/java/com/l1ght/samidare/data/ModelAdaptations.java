package com.l1ght.samidare.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class ModelAdaptations {
    private final ExistingFileHelper files;

    ModelAdaptations(ExistingFileHelper files) {
        this.files = files;
    }

    boolean hasModel(ResourceLocation model) {
        try {
            files.getResource(model, PackType.CLIENT_RESOURCES, ".json", "models");
            return true;
        } catch (FileNotFoundException exception) {
            return false;
        }
    }

    JsonObject load(ResourceLocation model) {
        try (var reader = files.getResource(model, PackType.CLIENT_RESOURCES, ".json", "models").openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not read model " + model, exception);
        }
    }

    record Gui(float x, float y, float scale) {}

    Gui fit(ResourceLocation id, float pitch, float yaw) {
        return fit(load(id), pitch, yaw);
    }

    Gui fit(JsonObject model, float pitch, float yaw) {
        var elements = new ArrayList<JsonObject>();
        collect(model, elements);
        var view = new Quaternionf().rotationXYZ(rad(pitch), rad(yaw), 0);
        var min = new Vector3f(Float.POSITIVE_INFINITY);
        var max = new Vector3f(Float.NEGATIVE_INFINITY);
        for (var element : elements) {
            var from = element.getAsJsonArray("from");
            var to = element.getAsJsonArray("to");
            for (int corner = 0; corner < 8; corner++) {
                var vertex = new Vector3f((corner % 2 == 0 ? from : to).get(0).getAsFloat(),
                        ((corner & 2) == 0 ? from : to).get(1).getAsFloat(),
                        ((corner & 4) == 0 ? from : to).get(2).getAsFloat());
                if (element.has("rotation")) {
                    var rotation = element.getAsJsonObject("rotation");
                    var origin = vector(rotation.getAsJsonArray("origin"));
                    float angle = rad(rotation.get("angle").getAsFloat());
                    vertex.sub(origin);
                    switch (rotation.get("axis").getAsString()) {
                        case "x" -> vertex.rotateX(angle);
                        case "y" -> vertex.rotateY(angle);
                        case "z" -> vertex.rotateZ(angle);
                    }
                    vertex.add(origin);
                }
                view.transform(vertex.sub(8, 8, 8));
                min.min(vertex);
                max.max(vertex);
            }
        }
        if (elements.isEmpty()) return new Gui(0, 0, .58f);
        float scale = Math.min(.76f, 13.6f / Math.max(max.x - min.x, max.y - min.y));
        return new Gui(-(min.x + max.x) * scale / 2, -(min.y + max.y) * scale / 2, scale);
    }

    private void collect(JsonObject model, List<JsonObject> elements) {
        if (model.has("elements")) model.getAsJsonArray("elements").forEach(element -> elements.add(element.getAsJsonObject()));
        else if (model.has("children")) model.getAsJsonObject("children").asMap().values().forEach(child -> collect(child.getAsJsonObject(), elements));
        else if (model.has("parent")) {
            var parent = ResourceLocation.parse(model.get("parent").getAsString());
            if (!parent.getPath().equals("block/block")) collect(load(parent), elements);
        }
    }

    static JsonObject mirroredDoor(JsonObject model) {
        transformElements(model, element -> {
            var from = element.getAsJsonArray("from");
            var to = element.getAsJsonArray("to");
            float x = from.get(0).getAsFloat();
            set(from, 0, 16 - to.get(0).getAsFloat());
            set(to, 0, 16 - x);
            var faces = element.getAsJsonObject("faces");
            var east = faces.remove("east");
            var west = faces.remove("west");
            if (east != null) faces.add("west", east);
            if (west != null) faces.add("east", west);
            for (var face : faces.asMap().values()) {
                var info = face.getAsJsonObject();
                if (info.has("uv")) {
                    var uv = info.getAsJsonArray("uv");
                    float start = uv.get(0).getAsFloat();
                    set(uv, 0, uv.get(2).getAsFloat());
                    set(uv, 2, start);
                }
                if (info.has("cullface")) {
                    String direction = info.get("cullface").getAsString();
                    info.addProperty("cullface", Map.of("east", "west", "west", "east").getOrDefault(direction, direction));
                }
            }
        });
        return model;
    }

    static JsonObject backlit(JsonObject model, JsonObject glow) {
        model.getAsJsonArray("elements").addAll(glow.getAsJsonArray("elements"));
        return emissive(model, name -> name.equals("glow"));
    }

    static JsonObject lightbox(JsonObject base, JsonObject lit) {
        var kept = new JsonArray();
        base.getAsJsonArray("elements").forEach(e -> {
            if (!e.getAsJsonObject().get("name").getAsString().equals("face")) kept.add(e);
        });
        kept.addAll(lit.getAsJsonArray("elements"));
        base.add("elements", kept);
        if (lit.has("textures")) lit.getAsJsonObject("textures").asMap().forEach((k, v) -> base.getAsJsonObject("textures").add(k, v));
        if (lit.has("render_type")) base.add("render_type", lit.get("render_type"));
        return emissive(base, name -> name.startsWith("mesh_face"));
    }

    static JsonObject streetLamp(JsonObject model) {
        return emissive(model, name -> name.equals("led") || name.equals("led_t"));
    }

    private static JsonObject emissive(JsonObject model, java.util.function.Predicate<String> glowing) {
        transformElements(model, element -> {
            if (!element.has("name") || !glowing.test(element.get("name").getAsString())) return;
            var faces = element.getAsJsonObject("faces");
            for (var face : faces.asMap().values()) {
                var lighting = new JsonObject();
                lighting.addProperty("block_light", 15);
                lighting.addProperty("sky_light", 15);
                lighting.addProperty("ambient_occlusion", false);
                face.getAsJsonObject().add("neoforge_data", lighting);
            }
        });
        return model;
    }

    static JsonObject mesh(JsonObject model) {
        model.addProperty("render_type", "minecraft:cutout");
        return model;
    }

    static JsonObject withoutElements(JsonObject model, java.util.function.Predicate<String> remove) {
        var kept = new JsonArray();
        if (model.has("elements")) {
            model.getAsJsonArray("elements").forEach(element -> {
                if (!remove.test(element.getAsJsonObject().get("name").getAsString())) kept.add(element);
            });
            model.add("elements", kept);
        }
        if (model.has("children")) {
            model.getAsJsonObject("children").asMap().values().forEach(child -> withoutElements(child.getAsJsonObject(), remove));
        }
        return model;
    }

    static JsonObject redRailJoin(JsonObject model, boolean east) {
        transformElements(model, element -> {
            if (!element.get("name").getAsString().startsWith("rail_")) return;
            set(element.getAsJsonArray(east ? "from" : "to"), 0, east ? 7.66f : 8.34f);
            var faces = element.getAsJsonObject("faces");
            faces.getAsJsonObject(east ? "west" : "east").remove("cullface");
        });
        return model;
    }

    static JsonObject stationBlank(JsonObject model, int col, int row) {
        model.getAsJsonObject("textures").addProperty("paper", "samidare:block/tram/station_sign_paper");
        transformElements(model, element -> {
            if (!element.get("name").getAsString().equals("board")) return;
            var faces = element.getAsJsonObject("faces");
            var from = element.getAsJsonArray("from");
            var to = element.getAsJsonArray("to");
            float x0 = 16 * col + from.get(0).getAsFloat(), x1 = 16 * col + to.get(0).getAsFloat();
            float v0 = (27 - 16 * row - to.get(1).getAsFloat()) / 4;
            float v1 = (27 - 16 * row - from.get(1).getAsFloat()) / 4;
            for (String face : List.of("north", "south")) {
                var paper = faces.getAsJsonObject(face);
                paper.addProperty("texture", "#paper");
                paper.add("uv", face.equals("north") ? rectangle((31.5f - x1) / 2, v0, (31.5f - x0) / 2, v1)
                        : rectangle((x0 - .5f) / 2, v0, (x1 - .5f) / 2, v1));
            }
        });
        return model;
    }

    static JsonObject diningTable(JsonObject model, int mask) {
        var parts = new JsonArray();
        boolean support = com.l1ght.samidare.block.DiningTableBlock.middleSupport(mask);
        for (var entry : model.getAsJsonArray("elements")) {
            var part = entry.getAsJsonObject();
            String name = part.get("name").getAsString();
            var from = part.getAsJsonArray("from");
            var to = part.getAsJsonArray("to");
            if (support && from.get(0).getAsFloat() < 4 && List.of("leg", "leg_taper", "foot", "stretch").contains(name)) {
                var leg = part.deepCopy();
                for (String end : List.of("from", "to")) {
                    var vertex = leg.getAsJsonArray(end);
                    set(vertex, 0, vertex.get(0).getAsFloat() + 6.3f);
                }
                parts.add(leg);
            }
            if (name.startsWith("nose_") || name.startsWith("apron_")) {
                int side = "nesw".indexOf(name.charAt(name.indexOf('_') + 1));
                if (side >= 0 && (mask & (1 << side)) != 0) continue;
                if (name.startsWith("nose_")) {
                    if (side % 2 == 0) extend(from, to, 0, mask, 8, 2);
                    else extend(from, to, 2, mask, 1, 4);
                }
            } else if (name.equals("top") || name.equals("top_bev")) {
                extend(from, to, 0, mask, 8, 2);
                extend(from, to, 2, mask, 1, 4);
                int i = 0;
                for (String side : List.of("north", "east", "south", "west")) {
                    if ((mask & (1 << i++)) != 0) part.getAsJsonObject("faces").remove(side);
                }
            } else if (name.equals("leg") || name.equals("leg_taper") || name.equals("foot")
                    || name.equals("blk") || name.equals("bracket")) {
                int edges = (from.get(0).getAsFloat() < 8 ? 8 : 2) | (from.get(2).getAsFloat() < 8 ? 1 : 4);
                if ((mask & edges) != 0) continue;
            } else if (name.equals("stretch") || name.equals("bolt")) {
                if (mask != 0) continue;
            }
            parts.add(part);
        }
        model.add("elements", parts);
        return model;
    }

    private static void extend(JsonArray from, JsonArray to, int axis, int mask, int low, int high) {
        if ((mask & low) != 0) set(from, axis, 0);
        if ((mask & high) != 0) set(to, axis, 16);
    }

    static JsonObject shelter(JsonObject model, int col, int row) {
        for (var layer : model.getAsJsonObject("children").asMap().values()) {
            var child = layer.getAsJsonObject();
            var elements = new JsonArray();
            for (var entry : child.getAsJsonArray("elements")) {
                var e = entry.getAsJsonObject();
                String name = e.get("name").getAsString();
                var from = e.getAsJsonArray("from");
                var to = e.getAsJsonArray("to");
                boolean side = col != 1 && (name.startsWith("post_") || name.startsWith("collar_") || name.equals("plate")
                        || name.startsWith("bolt") || name.startsWith("s_") || name.equals("gl_side")
                        || name.equals("strut") || name.equals("gusset"));
                if (side) {
                    float shift = col == 0 ? -13.2f : 13.2f;
                    shiftPoint(from, new float[]{shift, 0, 0}, 1);
                    shiftPoint(to, new float[]{shift, 0, 0}, 1);
                    if (e.has("rotation")) shiftPoint(e.getAsJsonObject("rotation").getAsJsonArray("origin"),
                            new float[]{shift, 0, 0}, 1);
                } else if (col != 1 && (name.equals("gl_back") || name.equals("rail") || name.equals("kick"))) {
                    if (col == 0) {
                        set(from, 0, 1.4f);
                        set(to, 0, 16);
                    } else {
                        set(from, 0, 0);
                        set(to, 0, 14.6f);
                    }
                }
                if (row == 1) {
                    if (to.get(1).getAsFloat() < 15.98f) continue;
                    set(from, 1, 0);
                    set(to, 1, 16);
                    e.remove("rotation");
                    var faces = e.getAsJsonObject("faces");
                    faces.remove("up");
                    faces.remove("down");
                }
                elements.add(e);
            }
            child.add("elements", elements);
        }
        return model;
    }

    static JsonObject exposedFaces(JsonObject model, String family) {
        if (family.equals("kitchen_base_cabinet_inner")) {
            withoutElements(model, "notch_down"::equals);
            for (var entry : model.getAsJsonArray("elements")) {
                var worktop = entry.getAsJsonObject();
                if (!worktop.get("name").getAsString().equals("worktop")) continue;
                var arm = worktop.deepCopy();
                set(worktop.getAsJsonArray("from"), 2, 1.8f);
                set(arm.getAsJsonArray("from"), 0, 14.2f);
                set(arm.getAsJsonArray("to"), 2, 1.8f);
                arm.getAsJsonObject("faces").remove("south");
                model.getAsJsonArray("elements").add(arm);
                break;
            }
        }
        transformElements(model, element -> {
            String name = element.get("name").getAsString();
            var to = element.getAsJsonArray("to");
            var faces = element.getAsJsonObject("faces");
            if (family.startsWith("bathtub") && (name.equals("body") || name.equals("rim_s"))) {
                copyFace(faces, "south", name.equals("body") ? "west" : "north", family.endsWith("c0") ? "west" : "east");
                if (name.equals("body")) {
                    copyFace(faces, "down", "south");
                    faces.remove("up");
                }
            }
            if (family.startsWith("kitchen_") && (name.startsWith("body") || name.equals("side_w") || name.equals("side_e")
                    || name.startsWith("kick")) || family.startsWith("bathroom_vanity") && (name.equals("body") || name.equals("kick"))
                    || family.startsWith("genkan_shoe_cabinet") && (name.equals("body") || name.equals("plinth"))) {
                if (to.get(2).getAsFloat() >= 15.5f) copyFace(faces, "south", "west", "east", "down", "north");
                if (name.startsWith("body") || name.startsWith("kick")) {
                    copyFace(faces, "west", "east", "down", "south", "north");
                    copyFace(faces, "east", "west", "down", "south", "north");
                    copyFace(faces, "down", "west", "east", "south", "north");
                }
            }
            if (family.startsWith("air_conditioner_wall") && (name.equals("body") || name.equals("plate"))) {
                copyFace(faces, "south", "west", "east", "up");
            }
            if (family.equals("kitchen_sink") && name.equals("body")) faces.remove("up");
            if (family.equals("washing_machine") && name.equals("top")) {
                copyFace(faces, "up", "north");
            }
            if (family.startsWith("sofa") && (name.equals("base_back") || name.equals("arm"))) {
                copyFace(faces, "south", "north", "east", "west", "up");
            }
            if (family.startsWith("restaurant_bar_counter") && name.equals("body")) {
                var from = element.getAsJsonArray("from");
                if (from.get(0).getAsFloat() > 0) copyFace(faces, "west", "south", "north");
                if (to.get(0).getAsFloat() < 16) copyFace(faces, "east", "south", "north");
            }
            if (family.startsWith("restaurant_booth") && name.equals("base")) {
                var from = element.getAsJsonArray("from");
                copyFace(faces, "north", "down");
                copyFace(faces, "south", "down");
                if (from.get(0).getAsFloat() > 0) copyFace(faces, "west", "down");
                if (to.get(0).getAsFloat() < 16) copyFace(faces, "east", "down");
            }
        });
        return model;
    }

    static JsonObject concreteArm(JsonObject source, double bottom, double top) {
        var model = new JsonObject();
        model.add("textures", source.getAsJsonObject("textures").deepCopy());
        model.add("elements", new JsonArray());
        addElement(model, "body", 5, bottom, 0, 11, top, 8);
        var arm = model.getAsJsonArray("elements").get(0).getAsJsonObject();
        var face = source.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("faces")
                .asMap().values().iterator().next();
        for (String side : List.copyOf(arm.getAsJsonObject("faces").keySet())) {
            arm.getAsJsonObject("faces").add(side, face.deepCopy());
        }
        arm.getAsJsonObject("faces").remove("south");
        return model;
    }

    private static void copyFace(JsonObject faces, String target, String... sources) {
        if (faces.has(target)) return;
        for (String source : sources) {
            if (!faces.has(source)) continue;
            var face = faces.getAsJsonObject(source).deepCopy();
            face.remove("cullface");
            faces.add(target, face);
            return;
        }
    }

    static JsonObject applianceOn(JsonObject model, String control, String id) {
        if (control.equals("power") || control.equals("wash") || control.equals("gas")) {
            emissive(model, name -> name.startsWith("led") || name.equals("ice_lamp"));
            if (control.equals("gas")) {
                model.getAsJsonObject("textures").addProperty("flame", "minecraft:block/light_blue_concrete");
                addElement(model, "flame", 3.7, 15.51, 7.9, 5.1, 15.75, 9.3);
                addElement(model, "flame", 10.9, 15.51, 7.9, 12.3, 15.75, 9.3);
                emissive(model, name -> name.equals("flame"));
            }
            if (id.equals("air_conditioner_outdoor")) {
                model.getAsJsonObject("textures").addProperty("power", "minecraft:block/lime_concrete");
                addElement(model, "power", 12.4, 11.5, 1.75, 13.1, 11.9, 2);
                emissive(model, name -> name.equals("power"));
            }
        } else if (control.equals("water")) {
            model.getAsJsonObject("textures").addProperty("water_flow", "minecraft:block/blue_ice");
            switch (id) {
                case "kitchen_sink" -> addElement(model, "water_flow", 2.15, 14.54, 4.15, 13.85, 14.60, 13.45);
                case "bathroom_vanity" -> {
                    boolean upper = false;
                    for (var part : model.getAsJsonArray("elements")) {
                        if (part.getAsJsonObject().get("name").getAsString().equals("tap_spout")) {
                            upper = true;
                            break;
                        }
                    }
                    if (upper) addElement(model, "water_flow", 7.93, -.06, 10.66, 8.07, .45, 10.8);
                    else {
                        addElement(model, "water_flow", 7.93, 12, 10.66, 8.07, 16, 10.8);
                        model.getAsJsonObject("textures").addProperty("water", "samidare:block/home/bathtub_water");
                        addElement(model, "water", 2.8, 12.2, 5.4, 13.2, 12.3, 12.4);
                    }
                }
            }
        } else if (control.equals("flush")) {
            withoutElements(model, name -> name.equals("water"));
        }
        return model;
    }

    static JsonObject bathtub(JsonObject source, String name, boolean filled) {
        var shell = exposedFaces(withoutElements(source.deepCopy(),
                part -> part.equals("back_slope") || part.equals("water")), name);
        if (!filled) return shell;

        var surface = withoutElements(source.deepCopy(), part -> !part.equals("water"));
        surface.getAsJsonObject("textures").addProperty("water", "samidare:block/home/bathtub_water");
        surface.addProperty("render_type", "minecraft:translucent");
        transformElements(surface, element -> {
            var faces = element.getAsJsonObject("faces");
            var top = faces.getAsJsonObject("up");
            top.addProperty("texture", "#water");
            top.add("uv", rectangle(0, 0, 16, 16));
            var topOnly = new JsonObject();
            topOnly.add("up", top);
            element.add("faces", topOnly);
        });
        var result = new JsonObject();
        result.addProperty("loader", "neoforge:composite");
        result.add("textures", shell.getAsJsonObject("textures").deepCopy());
        var children = new JsonObject();
        children.add("shell", shell);
        children.add("water", surface);
        result.add("children", children);
        return result;
    }

    static JsonObject applianceOpen(JsonObject model, String id) {
        if (id.equals("refrigerator")) {
            return refrigeratorOpen(model);
        }
        if (id.equals("toilet")) {
            withoutElements(model, "lid_c"::equals);
            transformElements(model, element -> {
                String name = element.get("name").getAsString();
                if (name.equals("lid") || name.equals("lid_f") || name.equals("lid_grip")) {
                    copyFace(element.getAsJsonObject("faces"), "down", "up", "north");
                    rotateRightAngle(element, 1, 2, 9.8f, 10.7f, 1);
                }
            });
        }
        if (id.equals("washing_machine")) {
            withoutElements(model, "top"::equals);
            transformElements(model, element -> {
                String name = element.get("name").getAsString();
                if (name.equals("lid") || name.equals("lid_frame") || name.equals("lid_grip")) {
                    copyFace(element.getAsJsonObject("faces"), "down", "up", "north");
                    rotateRightAngle(element, 1, 2, 14.6f, 12.8f, 1);
                }
            });
            model.getAsJsonObject("textures").addProperty("drum", "minecraft:block/smooth_stone");
            model.getAsJsonObject("textures").addProperty("drum_bottom", "minecraft:block/polished_andesite");
            addElement(model, "drum_bottom", 2.4, 5.8, 4.4, 13.6, 6, 12.8);
            addElement(model, "drum", 2.4, 6, 4.4, 3, 14.6, 12.8);
            addElement(model, "drum", 13, 6, 4.4, 13.6, 14.6, 12.8);
            addElement(model, "drum", 3, 6, 4.4, 13, 14.6, 5);
            addElement(model, "drum", 3, 6, 12.5, 13, 14.6, 12.8);
            addElement(model, "drum", 1, 14, 1, 2.4, 14.6, 15);
            addElement(model, "drum", 13.6, 14, 1, 15, 14.6, 15);
            addElement(model, "drum", 2.4, 14, 1, 13.6, 14.6, 4.4);
            addElement(model, "drum", 2.4, 14, 12.8, 13.6, 14.6, 15);
        }
        return model;
    }

    private static JsonObject refrigeratorOpen(JsonObject model) {
        var textures = model.getAsJsonObject("textures");
        textures.addProperty("interior", "minecraft:block/white_concrete");
        textures.addProperty("trim", "minecraft:block/light_gray_concrete");
        textures.addProperty("ice_blue", "minecraft:block/light_blue_concrete");
        textures.addProperty("paper", "minecraft:block/quartz_block_bottom");
        textures.addProperty("leaf", "minecraft:block/green_wool");
        textures.addProperty("carrot", "minecraft:block/orange_terracotta");
        textures.addProperty("juice", "minecraft:block/orange_concrete");
        textures.addProperty("meat", "minecraft:block/pink_terracotta");
        textures.addProperty("pack", "minecraft:block/blue_terracotta");

        boolean lower = model.getAsJsonArray("elements").asList().stream()
                .anyMatch(part -> part.getAsJsonObject().get("name").getAsString().equals("door_freezer"));
        withoutElements(model, name -> name.equals("gap0") || name.equals("gap1") || name.startsWith("gasket_"));
        int originalSize = model.getAsJsonArray("elements").size();
        transformElements(model, element -> {
            String name = element.get("name").getAsString();
            if (name.startsWith("door_")) {
                var liner = new JsonObject();
                liner.addProperty("texture", "#interior");
                liner.add("uv", rectangle(0, 0, 16, 16));
                element.getAsJsonObject("faces").add("south", liner);
            }
            if (name.startsWith("door_") || name.startsWith("grip") || name.startsWith("pocket_")
                    || name.startsWith("handle_main") || name.startsWith("hm_post")
                    || List.of("panel", "led", "logo", "magnet0", "magnet1", "note", "energy_label",
                            "ice_lamp").contains(name)) {
                rotateRightAngle(element, 0, 2, .2f, 2.4f, -1);
            }
        });

        if (lower) {
            refrigeratorDoorBin(model, 2.1, "trim");
            refrigeratorDoorBin(model, 9.15, "ice_blue");
        } else {
            refrigeratorDoorBin(model, 1.1, "trim");
            refrigeratorDoorBin(model, 7.1, "trim");
            refrigeratorBottle(model, 4.2, 1.4, 3.3, "juice");
            refrigeratorBottle(model, 6.5, 1.4, 3.3, "ice_blue");
        }
        var elements = model.getAsJsonArray("elements");
        for (int i = originalSize; i < elements.size(); i++) {
            rotateRightAngle(elements.get(i).getAsJsonObject(), 0, 2, .2f, 2.4f, -1);
        }

        double bottom = lower ? 1 : 0, top = lower ? 16 : 15.8;
        addElement(model, "interior", .21, bottom, 15.1, 15.79, top, 15.97);
        addElement(model, "interior", .21, bottom, 2.42, .76, top, 15.08);
        addElement(model, "interior", 15.24, bottom, 2.42, 15.79, top, 15.08);
        if (lower) {
            refrigeratorShelf(model, 1.05, "trim");
            refrigeratorShelf(model, 7.85, "ice_blue");
            refrigeratorShelf(model, 13.05, "ice_blue");
            // Produce rests in a shallow open bin. The freezer has its own liner and vent.
            addElement(model, "trim", .81, 1.45, 3.3, 15.19, 2.45, 3.85);
            addElement(model, "leaf", 3.0, 1.45, 5.5, 5.4, 3.6, 8.6);
            addElement(model, "leaf", 4.1, 1.45, 7.3, 6.7, 3.15, 9.7);
            addElement(model, "carrot", 8.1, 1.45, 5.3, 9.0, 2.35, 9.3);
            addElement(model, "carrot", 9.2, 1.45, 5.7, 10.1, 2.45, 9.9);
            addElement(model, "leaf", 8.25, 1.65, 9.32, 9.95, 2.28, 10.5);
            addElement(model, "ice_blue", .82, 8.25, 4.3, 1.2, 13.05, 15.02);
            addElement(model, "ice_blue", 14.8, 8.25, 4.3, 15.18, 13.05, 15.02);
            addElement(model, "trim", 2, 11.1, 14.7, 14, 12.4, 15.01);
            for (int slot = 0; slot < 5; slot++) {
                double x = 3 + 2 * slot;
                addElement(model, "pack", x, 11.55, 14.62, x + 1, 11.82, 14.69);
            }
            addElement(model, "pack", 2.1, 8.25, 5.8, 6.8, 9.25, 10.9);
            addElement(model, "paper", 2.5, 9.25, 6.4, 4.6, 9.35, 9.2);
            addElement(model, "paper", 8.2, 8.25, 6, 13.0, 8.6, 9.5);
            addElement(model, "meat", 8.55, 8.6, 6.35, 12.6, 9.42, 9.14);
            addElement(model, "paper", 10.28, 9.42, 6.42, 12.0, 9.52, 7.75);
        } else {
            refrigeratorShelf(model, 3.85, "trim");
            refrigeratorShelf(model, 9.15, "trim");
            addElement(model, "paper", 2.4, 4.25, 6.0, 4.8, 7.65, 8.35);
            addElement(model, "ice_blue", 2.65, 4.68, 5.9, 4.56, 6.25, 6.0);
            addElement(model, "paper", 2.65, 7.65, 6.25, 4.55, 8.08, 8.1);
            addElement(model, "ice_blue", 3.4, 8.08, 7.0, 4.05, 8.32, 7.65);
            refrigeratorBottle(model, 7.5, 4.25, 7.8, "leaf");
            refrigeratorBottle(model, 10.1, 4.25, 9.0, "juice");
            addElement(model, "trim", 3.0, 9.55, 6.6, 8.2, 10.65, 10.65);
            addElement(model, "ice_blue", 2.91, 10.65, 6.51, 8.29, 10.93, 10.74);
            addElement(model, "paper", 9.7, 9.55, 8.7, 12.8, 11.0, 11.5);
            addElement(model, "meat", 10.0, 10.05, 8.62, 12.5, 10.54, 8.7);
            addElement(model, "interior", .76, 15.15, 2.42, 15.24, 15.6, 15.1);
            addElement(model, "paper", 5.1, 14.9, 5.2, 10.9, 15.15, 7.4);
        }
        return model;
    }

    private static void refrigeratorShelf(JsonObject model, double y, String edge) {
        addElement(model, "trim", .77, y, 3.78, 15.23, y + .32, 15.1);
        addElement(model, edge, .77, y, 3.25, 15.23, y + .4, 3.78);
    }

    private static void refrigeratorDoorBin(JsonObject model, double y, String edge) {
        addElement(model, "interior", 1.8, y, 2.4, 14.2, y + .3, 5.1);
        addElement(model, edge, 1.8, y + .3, 4.78, 14.2, y + 1.32, 5.1);
        addElement(model, "interior", 1.8, y + .3, 2.41, 2.12, y + 1.32, 4.78);
        addElement(model, "interior", 13.88, y + .3, 2.41, 14.2, y + 1.32, 4.78);
    }

    private static void refrigeratorBottle(JsonObject model, double x, double y, double z, String color) {
        addElement(model, color, x, y, z, x + 1.34, y + 2.5, z + 1.34);
        addElement(model, color, x + .22, y + 2.5, z + .22, x + 1.12, y + 2.88, z + 1.12);
        addElement(model, "paper", x + .26, y + 2.88, z + .26, x + 1.08, y + 3.13, z + 1.08);
        addElement(model, "paper", x + .15, y + .56, z - .08, x + 1.19, y + 1.62, z);
    }

    static JsonObject joinNoticeBar(JsonObject model, int col) {
        transformElements(model, element -> {
            if (!element.get("name").getAsString().equals("plate_bar")) return;
            // Terminate inside the side posts so neither end cap is visible.
            set(element.getAsJsonArray(col == 0 ? "from" : "to"), 0, col == 0 ? 3.95f : 12.05f);
        });
        return model;
    }

    static JsonObject deskNoFlicker(JsonObject model) {
        return withoutElements(model, "pen_groove"::equals);
    }

    static JsonObject coolerClosed(JsonObject model) {
        transformElements(model, element -> {
            if (!element.get("name").getAsString().equals("head")) return;
            var faces = element.getAsJsonObject("faces");
            if (!faces.has("down")) copyFace(faces, "down", "east", "up");
        });
        return model;
    }

    static JsonObject busStopPole(JsonObject model) {
        withoutElements(model, name -> !name.startsWith("pole_"));
        transformElements(model, element -> {
            set(element.getAsJsonArray("from"), 1, 0);
            set(element.getAsJsonArray("to"), 1, 16);
        });
        return model;
    }

    static JsonObject hangingStationSign(JsonObject model, int col, int row) {
        withoutElements(model, name -> switch (name) {
            case "post", "post_cap", "base_plate", "clamp", "clamp_bolt", "bolt", "rib" -> true;
            default -> false;
        });
        if (row == 1) {
            double x = col == 0 ? 3.25 : 12.75;
            addElement(model, "body", x - .8, 11.7, 7.2, x + .8, 15.6, 8.8);
            addElement(model, "body", x - 1.8, 15.6, 6.2, x + 1.8, 16, 9.8);
            var elements = model.getAsJsonArray("elements");
            for (int i = elements.size() - 2; i < elements.size(); i++) {
                var faces = elements.get(i).getAsJsonObject().getAsJsonObject("faces");
                for (var face : faces.asMap().values()) {
                    face.getAsJsonObject().add("uv", rectangle(14.9375f, 8.0625f, 15.0625f, 8.1875f));
                }
            }
        }
        return model;
    }

    static JsonObject coolerOpen(JsonObject model) {
        transformElements(model, element -> {
            String name = element.get("name").getAsString();
            if (name.startsWith("d_") || name.equals("hdl")) rotateRightAngle(element, 0, 2, 1.1f, .3f, -1);
        });
        return model;
    }

    private static void rotateRightAngle(JsonObject element, int a, int b, float centerA, float centerB, int turn) {
        var from = element.getAsJsonArray("from");
        var to = element.getAsJsonArray("to");
        float a0 = from.get(a).getAsFloat() - centerA, a1 = to.get(a).getAsFloat() - centerA;
        float b0 = from.get(b).getAsFloat() - centerB, b1 = to.get(b).getAsFloat() - centerB;
        set(from, a, centerA + (turn > 0 ? -b1 : b0));
        set(to, a, centerA + (turn > 0 ? -b0 : b1));
        set(from, b, centerB + (turn > 0 ? a0 : -a1));
        set(to, b, centerB + (turn > 0 ? a1 : -a0));
        element.remove("rotation");
        var faces = element.getAsJsonObject("faces");
        String[] cycle = a == 0 ? new String[]{"east", "south", "west", "north"}
                : new String[]{"up", "south", "down", "north"};
        for (var face : java.util.List.copyOf(faces.keySet())) faces.getAsJsonObject(face).remove("cullface");
        var rotated = faces.deepCopy();
        for (String side : cycle) rotated.remove(side);
        for (int i = 0; i < cycle.length; i++) {
            var face = faces.get(cycle[i]);
            if (face != null) rotated.add(cycle[Math.floorMod(i + turn, 4)], face);
        }
        element.add("faces", rotated);
    }


    private static void addElement(JsonObject model, String texture, double x, double y, double z,
            double maxX, double maxY, double maxZ) {
        var element = new JsonObject();
        element.addProperty("name", texture);
        var from = new JsonArray();
        from.add(x); from.add(y); from.add(z);
        var to = new JsonArray();
        to.add(maxX); to.add(maxY); to.add(maxZ);
        element.add("from", from);
        element.add("to", to);
        var faces = new JsonObject();
        for (String side : List.of("north", "east", "south", "west", "up", "down")) {
            var face = new JsonObject();
            face.addProperty("texture", "#" + texture);
            face.add("uv", rectangle(6, 6, 10, 10));
            faces.add(side, face);
        }
        element.add("faces", faces);
        model.getAsJsonArray("elements").add(element);
    }

    private static JsonArray rectangle(float x, float y, float width, float height) {
        var uv = new JsonArray();
        uv.add(x); uv.add(y); uv.add(width); uv.add(height);
        return uv;
    }

    JsonObject shelf(String goods) {
        var shelf = load(model("block/konbini/konbini_shelf_single"));
        var products = load(model("block/konbini/konbini_shelf_goods_" + goods));
        shelf.getAsJsonArray("elements").addAll(products.getAsJsonArray("elements"));
        products.getAsJsonObject("textures").entrySet().forEach(entry ->
                shelf.getAsJsonObject("textures").add(entry.getKey(), entry.getValue()));
        return shelf;
    }

    static JsonObject guardrailSide(JsonObject model) {
        transformElements(model, element -> {
            String name = element.get("name").getAsString();
            if (!name.equals("top") && !name.equals("bottom")) return;
            var faces = element.getAsJsonObject("faces");
            for (String side : List.of("east", "west")) {
                if (faces.has(side)) continue;
                var face = faces.getAsJsonObject("north").deepCopy();
                face.remove("cullface");
                faces.add(side, face);
            }
        });
        return model;
    }

    static JsonObject autoDoorPart(JsonObject source, int slide, boolean frame) {
        var model = source.deepCopy();
        var children = model.getAsJsonObject("children");
        var solid = children.getAsJsonObject("solid");
        var elements = new JsonArray();
        for (var entry : solid.getAsJsonArray("elements")) {
            if (fixedDoorPost(entry.getAsJsonObject(), slide) == frame) elements.add(entry);
        }
        solid.add("elements", elements);
        if (frame) children.remove("glass");
        else closeDoorRailEnds(model);
        return model;
    }

    private static boolean fixedDoorPost(JsonObject element, int slide) {
        String name = element.get("name").getAsString();
        return switch (name) {
            case "st0" -> slide <= 0;
            case "st1" -> slide >= 0;
            default -> false;
        };
    }

    static JsonObject autoDoorOpen(JsonObject source, int shift, int slide) {
        var model = source.deepCopy();
        transformElements(model, element -> {
            if (fixedDoorPost(element, slide)) return;
            moveX(element.getAsJsonArray("from"), shift);
            moveX(element.getAsJsonArray("to"), shift);
            if (element.has("rotation")) moveX(element.getAsJsonObject("rotation").getAsJsonArray("origin"), shift);
        });
        closeDoorRailEnds(model);
        return model;
    }

    private static void closeDoorRailEnds(JsonObject model) {
        transformElements(model, element -> {
            if (!element.get("name").getAsString().startsWith("rail_")) return;
            var faces = element.getAsJsonObject("faces");
            for (String side : List.of("east", "west")) {
                if (!faces.has(side)) faces.add(side, faces.getAsJsonObject("north").deepCopy());
            }
        });
    }

    private static void moveX(JsonArray point, float offset) {
        set(point, 0, point.get(0).getAsFloat() + offset);
    }

    static JsonObject guardrailSingle(JsonObject model, float offset) {
        transformElements(model, element -> {
            moveZ(element.getAsJsonArray("from"), offset);
            moveZ(element.getAsJsonArray("to"), offset);
            if (element.has("rotation")) moveZ(element.getAsJsonObject("rotation").getAsJsonArray("origin"), offset);
        });
        return model;
    }

    static JsonObject moveVertically(JsonObject model, double offset) {
        transformElements(model, element -> translate(element, 1, offset));
        return model;
    }

    static JsonObject stationCabinetCells(JsonObject model) {
        // Blockbench's editable assembly fits [-16, 32]. MultiBlock columns use [0, -16, -32].
        transformElements(model, element -> translate(element, 0, -16));
        return model;
    }

    static JsonObject mountedFitting(JsonObject model, double dy, double dz) {
        transformElements(model, element -> {
            translate(element, 1, dy);
            translate(element, 2, dz);
        });
        return model;
    }

    static JsonObject shelterBay(JsonObject model, int column, int row) {
        shelter(model, column, row);
        if (column != 1) {
            return withoutElements(model, name -> name.startsWith("b_") || name.startsWith("slat")
                    || name.equals("nose") || name.equals("lean") || name.equals("lean_b"));
        }
        var glassLayer = model.getAsJsonObject("children").getAsJsonObject("glass");
        var solidLayer = model.getAsJsonObject("children").getAsJsonObject("solid");
        var rear = copyElement(glassLayer, "gl_back_a");
        var post = copyElement(solidLayer, "st_l");
        var kick = row == 0 ? copyElement(solidLayer, "kick_a") : null;
        var rail = row == 0 ? copyElement(solidLayer, "rail_a") : null;
        withoutElements(model, name -> name.startsWith("gl_back_") || name.startsWith("kick_") || name.startsWith("rail_")
                || name.startsWith("st_") || name.startsWith("leg") || name.startsWith("np_")
                || name.equals("ad") || name.equals("map") || name.equals("gl_ad") || name.equals("gl_map")
                || name.equals("top") || name.equals("bot"));
        resizeRearPanel(rear, 0, 16, row == 0 ? 3 : 0, row == 2 ? 7.4f : 16);
        resizeRearPanel(post, 7.56f, 8.44f, row == 0 ? .3f : 0, row == 2 ? 7.4f : 16);
        set(post.getAsJsonArray("from"), 2, 14.19f);
        set(post.getAsJsonArray("to"), 2, 15.48f);
        glassLayer.getAsJsonArray("elements").add(rear);
        solidLayer.getAsJsonArray("elements").add(post);
        if (row == 0) {
            resizeRearPanel(kick, 0, 16, .3f, 2.4f);
            resizeRearPanel(rail, 0, 16, 2.4f, 3);
            solidLayer.getAsJsonArray("elements").add(kick);
            solidLayer.getAsJsonArray("elements").add(rail);
        }
        return model;
    }

    private static JsonObject copyElement(JsonObject model, String name) {
        for (var entry : model.getAsJsonArray("elements")) {
            var element = entry.getAsJsonObject();
            if (element.get("name").getAsString().equals(name)) return element.deepCopy();
        }
        throw new IllegalArgumentException("Missing shelter profile " + name);
    }

    private static void resizeRearPanel(JsonObject element, float x0, float x1, float y0, float y1) {
        var from = element.getAsJsonArray("from");
        var to = element.getAsJsonArray("to");
        set(from, 0, x0);
        set(to, 0, x1);
        set(from, 1, y0);
        set(to, 1, y1);
    }

    private static void translate(JsonObject element, int axis, double offset) {
        move(element.getAsJsonArray("from"), axis, offset);
        move(element.getAsJsonArray("to"), axis, offset);
        if (element.has("rotation")) move(element.getAsJsonObject("rotation").getAsJsonArray("origin"), axis, offset);
    }

    private static void move(JsonArray point, int axis, double offset) {
        double value = point.get(axis).getAsDouble() + offset;
        point.set(axis, new com.google.gson.JsonPrimitive(Math.round(value * 100000) / 100000d));
    }

    static JsonObject roadSign(JsonObject model, double depthOffset, boolean longArm, String shaftParent) {
        if (longArm && shaftParent != null) {
            model = withoutElements(model, name -> name.equals("bracket") || name.equals("clamp"));
        }
        transformElements(model, element -> {
            translate(element, 2, depthOffset);
            element.getAsJsonObject("faces").asMap().values().forEach(face -> face.getAsJsonObject().remove("cullface"));
        });
        if (shaftParent == null) return model;

        var pole = new JsonObject();
        pole.addProperty("parent", shaftParent);
        var layers = new JsonObject();
        layers.add("sign", model);
        layers.add("pole", pole);
        var composite = new JsonObject();
        composite.addProperty("loader", "neoforge:composite");
        composite.add("textures", model.getAsJsonObject("textures").deepCopy());
        composite.add("children", layers);
        return composite;
    }

    static JsonObject fascia(JsonObject model, boolean up, boolean down) {
        JsonArray attached = new JsonArray();
        for (var entry : model.getAsJsonArray("elements")) {
            JsonObject element = entry.getAsJsonObject();
            String name = element.get("name").getAsString();
            switch (name) {
                case "bk2", "bk13", "conduit" -> { continue; }
                case "top", "lip_t", "coping" -> { if (up) continue; }
                case "bottom", "lip_b", "dl3", "dl11" -> { if (down) continue; }
                case "back" -> {
                    set(element.getAsJsonArray("from"), 2, 11);
                    set(element.getAsJsonArray("to"), 2, 16);
                    if (up) {
                        set(element.getAsJsonArray("to"), 1, 16);
                        element.getAsJsonObject("faces").remove("up");
                    }
                    if (down) {
                        set(element.getAsJsonArray("from"), 1, 0);
                        element.getAsJsonObject("faces").remove("down");
                    }
                }
                case "body" -> {
                    element.addProperty("shade", false);
                    if (up) attached.add(fasciaInfill(element, 14, 16, "upper_join"));
                    if (down) {
                        attached.add(fasciaInfill(element, 0, 6.5f, "lower_join"));
                        set(element.getAsJsonArray("from"), 1, 6.5f);
                        JsonArray uv = element.getAsJsonObject("faces").getAsJsonObject("north").getAsJsonArray("uv");
                        float top = uv.get(1).getAsFloat();
                        set(uv, 3, top + (uv.get(3).getAsFloat() - top) * .625f);
                    }
                }
                default -> {}
            }
            element.getAsJsonObject("faces").asMap().values().forEach(face -> face.getAsJsonObject().remove("cullface"));
            attached.add(element);
        }
        model.add("elements", attached);
        model.remove("groups");
        model.addProperty("ambientocclusion", false);
        return model;
    }

    private static JsonObject fasciaInfill(JsonObject source, float low, float high, String name) {
        JsonObject infill = source.deepCopy();
        infill.addProperty("name", name);
        set(infill.getAsJsonArray("from"), 1, low);
        set(infill.getAsJsonArray("to"), 1, high);
        JsonObject faces = infill.getAsJsonObject("faces");
        JsonArray uv = faces.getAsJsonObject("north").getAsJsonArray("uv");
        float first = uv.get(1).getAsFloat();
        float last = uv.get(3).getAsFloat();
        set(uv, 1, first + (last - first) * .045f);
        set(uv, 3, first + (last - first) * .18f);
        faces.remove(name.equals("upper_join") ? "down" : "up");
        faces.asMap().values().forEach(face -> face.getAsJsonObject().remove("cullface"));
        return infill;
    }

    static JsonObject redRailOffset(JsonObject model, float offset, boolean corner) {
        transformElements(model, element -> {
            var from = element.getAsJsonArray("from");
            var to = element.getAsJsonArray("to");
            if (corner) {
                moveCornerAxis(from, to, 0, offset);
                moveCornerAxis(from, to, 2, offset);
            } else {
                moveZ(from, offset);
                moveZ(to, offset);
            }
            if (element.has("rotation")) {
                var origin = element.getAsJsonObject("rotation").getAsJsonArray("origin");
                if (corner) set(origin, 0, origin.get(0).getAsFloat() + offset);
                moveZ(origin, offset);
            }
        });
        return model;
    }

    static JsonObject panelPost(JsonObject model, float dx, float dz) {
        transformElements(model, element -> {
            for (String key : List.of("from", "to")) {
                moveX(element.getAsJsonArray(key), dx);
                moveZ(element.getAsJsonArray(key), dz);
            }
            if (element.has("rotation")) {
                var origin = element.getAsJsonObject("rotation").getAsJsonArray("origin");
                moveX(origin, dx);
                moveZ(origin, dz);
            }
        });
        return model;
    }

    static JsonObject panelSide(JsonObject model, float dx, float reach) {
        float scale = (8 + reach) / 8;
        transformElements(model, element -> {
            var from = element.getAsJsonArray("from");
            var to = element.getAsJsonArray("to");
            moveX(from, dx);
            moveX(to, dx);
            float min = from.get(2).getAsFloat(), max = to.get(2).getAsFloat();
            float shift;
            if (min <= 0.01f && max >= 7.5f) {
                set(to, 2, max + reach);
                shift = 0;
            } else {
                shift = min <= 0.01f ? 0 : (min + max) / 2 * (scale - 1);
                moveZ(from, shift);
                moveZ(to, shift);
            }
            if (element.has("rotation")) {
                var origin = element.getAsJsonObject("rotation").getAsJsonArray("origin");
                moveX(origin, dx);
                moveZ(origin, shift);
            }
        });
        return model;
    }

    private static void moveCornerAxis(JsonArray from, JsonArray to, int axis, float offset) {
        float min = from.get(axis).getAsFloat();
        float max = to.get(axis).getAsFloat();
        set(from, axis, min == 0 ? 0 : min + offset);
        set(to, axis, max == 16 ? 16 : max + offset);
    }

    private static void moveZ(JsonArray point, float offset) {
        set(point, 2, point.get(2).getAsFloat() + offset);
    }

    JsonObject coolerItem() {
        return load(model("block/konbini/konbini_cooler_single")).getAsJsonObject("children").getAsJsonObject("solid");
    }

    JsonObject vending(String name) {
        var color = load(model("block/vending/" + name));
        var base = load(ResourceLocation.parse(color.get("parent").getAsString()));
        color.getAsJsonObject("textures").entrySet().forEach(entry ->
                base.getAsJsonObject("textures").add(entry.getKey(), entry.getValue()));
        transformElements(base, element -> {
            String part = element.get("name").getAsString();
            if (!part.equals("side_l") && !part.equals("side_r") && !part.equals("back")) return;
            var faces = element.getAsJsonObject("faces");
            if (!faces.has("down")) faces.add("down", faces.getAsJsonObject("south").deepCopy());
        });
        return base;
    }

    static ResourceLocation model(String path) {
        return ResourceLocation.fromNamespaceAndPath("samidare", path);
    }

    static JsonObject windowCorner(JsonObject model, String part) {
        if (part.equals("mullion")) {
            var elements = new JsonArray();
            var post = model.getAsJsonArray("elements").get(0).getAsJsonObject();
            post.remove("rotation");
            set(post.getAsJsonArray("from"), 0, 6.4f);
            set(post.getAsJsonArray("to"), 0, 9.6f);
            elements.add(post);
            model.add("elements", elements);
        } else if (part.equals("glass")) {
            turnWindowElements(model.getAsJsonObject("children").getAsJsonObject("glass"), false);
        } else {
            turnWindowElements(model, true);
        }
        return model;
    }

    static JsonObject lowSlopeCoping(JsonObject model) {
        var elements = model.getAsJsonArray("elements");
        for (int index = 0; index < elements.size(); index++) {
            var slope = elements.get(index).getAsJsonObject();
            if (!slope.get("name").getAsString().equals("slope")) continue;
            elements.remove(index);
            var from = slope.getAsJsonArray("from");
            var to = slope.getAsJsonArray("to");
            var rotation = slope.getAsJsonObject("rotation");
            float start = from.get(2).getAsFloat();
            float end = to.get(2).getAsFloat();
            float rise = (float) Math.tan(rad(rotation.get("angle").getAsFloat()));
            for (int step = 0; step < 4; step++) {
                var strip = slope.deepCopy();
                strip.remove("rotation");
                float middle = (end - start) * (step + .5f) / 4;
                var bottom = strip.getAsJsonArray("from");
                var top = strip.getAsJsonArray("to");
                set(bottom, 2, start + (end - start) * step / 4);
                set(top, 2, start + (end - start) * (step + 1) / 4);
                set(top, 1, to.get(1).getAsFloat() - rise * middle);
                var faces = strip.getAsJsonObject("faces");
                if (step > 0 && faces.has("north")) faces.remove("north");
                if (step < 3 && faces.has("south")) faces.remove("south");
                if (step < 3 && !faces.has("south")) {
                    var face = slope.getAsJsonObject("faces").getAsJsonObject("up").deepCopy();
                    faces.add("south", face);
                }
                elements.add(strip);
            }
            break;
        }
        return model;
    }

    static JsonObject visibleElements(JsonObject model) {
        model.getAsJsonArray("elements").asList().removeIf(element ->
                element.getAsJsonObject().getAsJsonObject("faces").size() == 0);
        return model;
    }

    static JsonObject openedMeshGate(JsonObject model) {
        transformElements(model, element -> {
            String name = element.get("name").getAsString();
            if (name.equals("hinge_post") || name.startsWith("knuckle") || name.startsWith("pin")) return;
            final float hingeX = 2.05f, hingeZ = 8;
            var rotation = element.getAsJsonObject("rotation");
            rotateRightAngle(element, 0, 2, hingeX, hingeZ, 1);
            if (name.equals("diag") && rotation != null) {
                var origin = rotation.getAsJsonArray("origin");
                float x = origin.get(0).getAsFloat(), z = origin.get(2).getAsFloat();
                set(origin, 0, hingeX + hingeZ - z);
                set(origin, 2, hingeZ + x - hingeX);
                rotation.addProperty("axis", "x");
                rotation.addProperty("angle", -rotation.get("angle").getAsFloat());
                element.add("rotation", rotation);
            }
            if (name.equals("drop_rod") || name.equals("drop_lift")) {
                for (String edge : new String[]{"from", "to"}) {
                    var point = element.getAsJsonArray(edge);
                    set(point, 1, point.get(1).getAsFloat() + .92f);
                }
            }
            var faces = element.getAsJsonObject("faces");
            for (String side : new String[]{"up", "down"}) {
                if (!faces.has(side)) continue;
                var face = faces.getAsJsonObject(side);
                int uvRotation = face.has("rotation") ? face.get("rotation").getAsInt() : 0;
                face.addProperty("rotation", (uvRotation + (side.equals("up") ? 90 : 270)) % 360);
            }
        });
        return model;
    }

    static JsonObject modelItem(List<JsonObject> parts, List<float[]> offsets, float scale) {
        var result = new JsonObject();
        result.addProperty("loader", "neoforge:composite");
        var children = new JsonObject();
        for (int index = 0; index < parts.size(); index++) {
            var source = parts.get(index);
            float[] shift = offsets.get(index);
            var layers = source.has("children") ? source.getAsJsonObject("children").asMap() : Map.of("solid", source);
            for (var layer : layers.entrySet()) {
                var child = layer.getValue().getAsJsonObject().deepCopy();
                transformElements(child, element -> {
                    for (var key : List.of("from", "to")) shiftPoint(element.getAsJsonArray(key), shift, scale);
                    if (element.has("rotation")) {
                        shiftPoint(element.getAsJsonObject("rotation").getAsJsonArray("origin"), shift, scale);
                    }
                });
                children.add("part_" + index + "_" + layer.getKey(), child);
                if (!result.has("textures") && child.has("textures")) {
                    result.add("textures", child.getAsJsonObject("textures").deepCopy());
                }
            }
        }
        result.add("children", children);
        return result;
    }

    private static void shiftPoint(JsonArray point, float[] shift, float scale) {
        for (int axis = 0; axis < 3; axis++) set(point, axis, (point.get(axis).getAsFloat() + shift[axis]) * scale);
    }

    private static void turnWindowElements(JsonObject model, boolean trim) {
        var corner = new JsonArray();
        for (var entry : model.getAsJsonArray("elements")) {
            var west = entry.getAsJsonObject();
            west.remove("rotation");
            var from = west.getAsJsonArray("from");
            var to = west.getAsJsonArray("to");
            boolean mainTrim = trim && !west.get("name").getAsString().startsWith("bd_");
            float westEnd = mainTrim ? 16 - from.get(2).getAsFloat() : 6.4f;
            float northEnd = mainTrim ? from.get(2).getAsFloat() : 6.4f;
            set(to, 0, westEnd);
            var westFaces = west.getAsJsonObject("faces");
            if (mainTrim) westFaces.add("east", westFaces.getAsJsonObject("south").deepCopy());
            corner.add(west);

            var north = west.deepCopy();
            var northFrom = north.getAsJsonArray("from");
            var northTo = north.getAsJsonArray("to");
            set(northFrom, 0, 16 - to.get(2).getAsFloat());
            set(northTo, 0, 16 - from.get(2).getAsFloat());
            set(northFrom, 2, 0);
            set(northTo, 2, northEnd);
            var northFaces = north.getAsJsonObject("faces");
            northFaces.remove("east");
            var front = northFaces.remove("north");
            var back = northFaces.remove("south");
            if (front != null) northFaces.add("east", front);
            if (back != null) northFaces.add("west", back);
            corner.add(north);
        }
        model.add("elements", corner);
    }

    static JsonObject scaledModel(JsonObject model, int sourceCol, int sourceRow, float scaleX, float scaleY, float scaleZ) {
        transformElements(model, element -> {
            scaleModelPoint(element.getAsJsonArray("from"), sourceCol, sourceRow, scaleX, scaleY, scaleZ);
            scaleModelPoint(element.getAsJsonArray("to"), sourceCol, sourceRow, scaleX, scaleY, scaleZ);
            if (element.has("rotation")) {
                scaleModelPoint(element.getAsJsonObject("rotation").getAsJsonArray("origin"),
                        sourceCol, sourceRow, scaleX, scaleY, scaleZ);
            }
        });
        return model;
    }

    private static void scaleModelPoint(JsonArray point, int col, int row, float scaleX, float scaleY, float scaleZ) {
        set(point, 0, (point.get(0).getAsFloat() + 16 * col) * scaleX);
        set(point, 1, (point.get(1).getAsFloat() + 16 * row) * scaleY);
        set(point, 2, 8 + (point.get(2).getAsFloat() - 8) * scaleZ);
    }

    static JsonObject positiveCell(JsonObject source, int col, int row) {
        return clipCell(source, 16 * col, 16 * row, 16 * col, 16 * (col + 1), 16 * row, 16 * (row + 1));
    }

    static JsonObject cell(JsonObject source, int col, int row, int width) {
        float x = -16 * col, y = 16 * row;
        return clipCell(source, x, y,
                col < width - 1 ? x : Float.NEGATIVE_INFINITY, col > 0 ? x + 16 : Float.POSITIVE_INFINITY,
                row > 0 ? y : Float.NEGATIVE_INFINITY, row == 0 ? 16 : Float.POSITIVE_INFINITY);
    }

    private static JsonObject clipCell(JsonObject source, float offsetX, float offsetY,
            float minX, float maxX, float minY, float maxY) {
        var result = source.deepCopy();
        if (result.has("elements")) {
            var clipped = new JsonArray();
            for (var entry : result.getAsJsonArray("elements")) {
                JsonObject element = cellElement(entry.getAsJsonObject(), offsetX, offsetY, minX, maxX, minY, maxY);
                if (element != null) clipped.add(element);
            }
            result.add("elements", clipped);
        }
        if (result.has("children")) {
            var children = result.getAsJsonObject("children");
            for (String name : List.copyOf(children.keySet())) {
                children.add(name, clipCell(children.getAsJsonObject(name), offsetX, offsetY, minX, maxX, minY, maxY));
            }
        }
        return result;
    }

    private static JsonObject cellElement(JsonObject element, float offsetX, float offsetY,
            float minX, float maxX, float minY, float maxY) {
        var from = element.getAsJsonArray("from");
        var to = element.getAsJsonArray("to");
        var before = vector(from);
        var after = vector(to);
        var low = new Vector3f(before);
        var high = new Vector3f(after);
        low.x = Math.max(low.x, minX);
        high.x = Math.min(high.x, maxX);
        low.y = Math.max(low.y, minY);
        high.y = Math.min(high.y, maxY);
        if (low.x >= high.x || low.y >= high.y || low.z >= high.z) return null;
        var faces = element.getAsJsonObject("faces");
        for (String direction : List.copyOf(faces.keySet())) {
            FaceAxes axes = FaceAxes.valueOf(direction.toUpperCase(java.util.Locale.ROOT));
            if ((axes.positive ? after.get(axes.normal) != high.get(axes.normal) : before.get(axes.normal) != low.get(axes.normal))) {
                faces.remove(direction);
                continue;
            }
            var face = faces.getAsJsonObject(direction);
            if (face.has("uv")) {
                if (face.has("rotation") && face.get("rotation").getAsInt() != 0
                        && (!before.equals(low) || !after.equals(high))) {
                    throw new IllegalArgumentException("Rotated UV on a split face: " + element);
                }
                var uv = face.getAsJsonArray("uv");
                cropUV(uv, 0, axes.u, before, after, low, high);
                cropUV(uv, 1, axes.v, before, after, low, high);
            }
            face.remove("cullface");
        }
        if (faces.size() == 0) return null;
        set(from, 0, low.x - offsetX);
        set(to, 0, high.x - offsetX);
        set(from, 1, low.y - offsetY);
        set(to, 1, high.y - offsetY);
        if (element.has("rotation")) {
            var origin = element.getAsJsonObject("rotation").getAsJsonArray("origin");
            set(origin, 0, origin.get(0).getAsFloat() - offsetX);
            set(origin, 1, origin.get(1).getAsFloat() - offsetY);
        }
        return element;
    }

    private static void cropUV(JsonArray uv, int index, int signedAxis, Vector3f before, Vector3f after,
            Vector3f low, Vector3f high) {
        int axis = Math.abs(signedAxis) - 1;
        float min = before.get(axis), max = after.get(axis);
        if (low.get(axis) == min && high.get(axis) == max) return;
        float start = uv.get(index).getAsFloat(), size = uv.get(index + 2).getAsFloat() - start;
        float fractionStart = (signedAxis > 0 ? low.get(axis) - min : max - high.get(axis)) / (max - min);
        float fractionEnd = (signedAxis > 0 ? high.get(axis) - min : max - low.get(axis)) / (max - min);
        set(uv, index, start + fractionStart * size);
        set(uv, index + 2, start + fractionEnd * size);
    }

    private enum FaceAxes {
        NORTH(2, false, -1, -2), SOUTH(2, true, 1, -2), EAST(0, true, -3, -2),
        WEST(0, false, 3, -2), UP(1, true, 1, 3), DOWN(1, false, 1, -3);

        final int normal, u, v;
        final boolean positive;

        FaceAxes(int normal, boolean positive, int u, int v) {
            this.normal = normal;
            this.positive = positive;
            this.u = u;
            this.v = v;
        }
    }

    private static void transformElements(JsonObject model, java.util.function.Consumer<JsonObject> edit) {
        if (model.has("elements")) model.getAsJsonArray("elements").forEach(element -> edit.accept(element.getAsJsonObject()));
        if (model.has("children")) model.getAsJsonObject("children").asMap().values()
                .forEach(child -> transformElements(child.getAsJsonObject(), edit));
    }

    private static void set(JsonArray values, int index, float value) {
        values.set(index, new com.google.gson.JsonPrimitive(value));
    }

    private static Vector3f vector(JsonArray array) {
        return new Vector3f(array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat());
    }

    private static float rad(float degrees) {
        return (float) Math.toRadians(degrees);
    }
}
