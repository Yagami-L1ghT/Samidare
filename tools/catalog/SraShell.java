import com.google.gson.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Build-only shell pass on the cooked models. Neither texture resampling nor a
 * second live model: ports inherit the same JSON, including vanilla cullface. */
final class SraShell {
    private static final String ROOT = "assets/samidare/models/block/";
    private static final String[] SIDES = {"west", "east", "down", "up", "north", "south"};
    private final Path raw, overlay;
    private int removed, grouped;
    private final Gson gson = new GsonBuilder().disableHtmlEscaping().create();

    private SraShell(Path raw, Path overlay) { this.raw = raw; this.overlay = overlay; }

    static void compile(Path raw, Path overlay) throws IOException {
        var pass = new SraShell(raw, overlay);
        for (String run : List.of("single", "left", "middle", "right")) {
            pass.emit("home/danchi_corridor_railing_" + run, Kind.INTERIOR);
            for (String stack : List.of("", "_up", "_down", "_both")) {
                pass.emit("structure/curtain_wall_glass_" + run + stack, Kind.CURTAIN);
            }
        }
        pass.emit("structure/rail_ballast_track", Kind.TRACK);
        pass.emit("structure/alc_white_vjoint", Kind.VERTICAL);
        pass.emit("structure/alc_beige_vjoint", Kind.VERTICAL);
        pass.emit("door/lattice_window", Kind.LATTICE);
        for (String door : List.of("door_sugi", "door_fire_steel")) {
            for (String pose : List.of("", "_open", "_r", "_r_open")) {
                for (int row = 0; row < 2; row++) pass.emit("door/" + door + pose + "_r" + row, Kind.INTERIOR);
            }
        }
        pass.emit("structure/flat_roof_coping", Kind.COPING);
        pass.emit("fence/green_mesh_side_cutout", Kind.MESH);
        pass.emit("light/ceiling_downlight", Kind.LAMP);
        pass.emit("light/ceiling_downlight_lit_emissive", Kind.LAMP);
        System.out.println("SRA shell: " + pass.removed + " sealed faces, " + pass.grouped + " directional caps");
    }

    private enum Kind { CURTAIN, COPING, MESH, LAMP, TRACK, VERTICAL, LATTICE, INTERIOR }

    private void emit(String id, Kind kind) throws IOException {
        String name = ROOT + id + ".json";
        Path dst = overlay.resolve(name), src = Files.exists(dst) ? dst : raw.resolve(name);
        if (!Files.isRegularFile(src)) return; // subset / compiler fixtures
        JsonObject model = JsonParser.parseString(Files.readString(src)).getAsJsonObject();
        int initial = removed + grouped;
        if (kind == Kind.LATTICE) {
            if (!"neoforge:composite".equals(SraAtlas.text(model, "loader"))) return;
            var children = model.getAsJsonObject("children");
            if (children == null || !children.has("solid") || !children.has("glass")) return;
            var frame = children.getAsJsonObject("solid");
            var glass = children.getAsJsonObject("glass");
            if (!solid(frame) || !"minecraft:translucent".equals(SraAtlas.text(glass,"render_type"))) return;
            var cover = envelopes(frame);
            closed(glass, cover);
            closed(frame, cover);
        } else if (kind == Kind.CURTAIN) {
            if (!"neoforge:composite".equals(SraAtlas.text(model, "loader"))) return;
            var children = model.getAsJsonObject("children");
            if (children == null || !children.has("body") || !children.has("glass")) return;
            var body = children.getAsJsonObject("body");
            var pane = children.getAsJsonObject("glass");
            if (!"minecraft:solid".equals(SraAtlas.text(body, "render_type")) ||
                    !"minecraft:translucent".equals(SraAtlas.text(pane, "render_type"))) return;
            closed(body, body);
            closed(pane, body); // Glass can be covered by the frame, never the reverse.
        } else if (model.has("elements") && !model.has("loader")) {
            if (kind == Kind.TRACK || kind == Kind.VERTICAL || kind == Kind.INTERIOR) {
                if (!solid(model)) return;
                closed(model, envelopes(model));
            } else if (kind == Kind.COPING || kind == Kind.LAMP) {
                String layer = SraAtlas.text(model, "render_type");
                if (!layer.isEmpty() && !layer.equals("minecraft:solid")) return;
                closed(model, model);
            }
            for (var element : model.getAsJsonArray("elements")) {
                var e = element.getAsJsonObject();
                if (kind == Kind.TRACK && !e.has("rotation") && coord(e, 4) == 0 && coord(e, 5) == 16) {
                    group(e, "north"); group(e, "south");
                } else if (kind == Kind.VERTICAL && !e.has("rotation") && coord(e, 2) == 0 && coord(e, 3) == 16) {
                    group(e, "down"); group(e, "up");
                } else if (kind == Kind.COPING && !e.has("rotation") && coord(e, 0) == 0 && coord(e, 1) == 16) {
                    group(e, "west"); group(e, "east");
                } else if (kind == Kind.MESH && coord(e, 4) == 0 &&
                        Set.of("rail", "tension").contains(SraAtlas.text(e, "name")) &&
                        (!e.has("rotation") || "z".equals(SraAtlas.text(e.getAsJsonObject("rotation"), "axis")))) {
                    group(e, "north"); // Multipart rotates this direction with the arm.
                } else if (kind == Kind.LAMP && !e.has("rotation") && coord(e, 3) == 16) {
                    group(e, "up");
                }
            }
        }
        if (initial == removed + grouped) return;
        Files.createDirectories(dst.getParent());
        Files.writeString(dst, gson.toJson(model) + "\n");
    }

    private void group(JsonObject e, String dir) {
        var face = e.getAsJsonObject("faces").getAsJsonObject(dir);
        if (face == null || face.has("cullface")) return;
        face.addProperty("cullface", dir);
        grouped++;
    }

    private static double coord(JsonObject e, int face) {
        return e.getAsJsonArray((face & 1) == 0 ? "from" : "to").get(face / 2).getAsDouble();
    }

    // Require a positive-volume opaque neighbour in the very same local basis,
    // touching exactly at this plane and spanning both projected axes in full.
    // No epsilons, union estimates, cross-state assumptions or alpha guesses.
    private static boolean sealed(JsonObject e, int face, JsonObject other) {
        if (e == other || !Objects.equals(e.get("rotation"), other.get("rotation")) ||
                coord(e, face) != coord(other, face ^ 1)) return false;
        for (int lo = 0; lo < 6; lo += 2) {
            if (coord(e,lo) >= coord(e,lo+1) || coord(other,lo) >= coord(other,lo+1)) return false;
            if (lo != (face & ~1) && (coord(e,lo) < coord(other,lo) || coord(e,lo+1) > coord(other,lo+1))) return false;
        }
        return true;
    }

    private static boolean solid(JsonObject model) {
        String layer = SraAtlas.text(model, "render_type");
        return model.has("elements") && !model.has("loader") && (layer.isEmpty() || layer.equals("minecraft:solid"));
    }

    // Snapshot original six-sided solids before pruning either half of a join.
    // A decorative sheet, even with a positive bounding box, is not an occluder.
    private static JsonObject envelopes(JsonObject model) {
        var list = new JsonArray();
        for (var part : model.getAsJsonArray("elements")) {
            var faces = part.getAsJsonObject().getAsJsonObject("faces");
            if (faces != null && faces.keySet().containsAll(Arrays.asList(SIDES))) list.add(part);
        }
        var result = new JsonObject();
        result.add("elements", list);
        return result;
    }

    private void closed(JsonObject target, JsonObject opaque) {
        if (!target.has("elements") || !opaque.has("elements")) return;
        for (var element : target.getAsJsonArray("elements")) {
            var e = element.getAsJsonObject();
            var faces = e.getAsJsonObject("faces");
            for (int i = 0; i < SIDES.length && faces.size() > 1; ++i) {
                if (!faces.has(SIDES[i])) continue;
                for (var other : opaque.getAsJsonArray("elements")) {
                    if (!sealed(e, i, other.getAsJsonObject())) continue;
                    faces.remove(SIDES[i]);
                    removed++;
                    break;
                }
            }
        }
    }
}
