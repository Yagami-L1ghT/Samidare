package com.l1ght.samidare.client;

import com.google.gson.*;
import com.l1ght.samidare.client.model.*;
import java.io.*;
import java.util.*;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.cuboid.*;
import net.minecraft.client.resources.model.sprite.*;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.*;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
import org.joml.*;

/** Bake Samidare's shared model assets without requiring a second platform's model loader. */
public final class SceneModels {
    private SceneModels() {}

    // Nested fixtures are private geometry too. The common model parser only
    // needs vanilla fields (including the child's own parent and texture slots).
    private static String vanillaPart(JsonObject part) {
        if (ModelSource.loader(part) == null) return part.toString();
        var shell = new JsonObject();
        for (String key : List.of("parent", "textures", "ambientocclusion", "gui_light", "display", "overrides", "elements")) {
            if (part.has(key)) shell.add(key, part.get(key));
        }
        return shell.toString();
    }
    private static final Gson JSON = new Gson();

    public static SceneModel bake(ResolvedModel model, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                                   ModelState state, SceneModel vanilla) {
        JsonObject source = null;
        RenderType layer = null;
        for (ResolvedModel it = model; it != null; it = it.parent()) {
            var json = it.wrapped() instanceof ModelSource source261 ? source261.samidare$json() : null;
            if (json == null) continue;
            if (layer == null) layer = layer(json, null);
            if (ModelSource.loader(json) != null || json.has("elements")) { source = json; break; }
        }
        if (source == null && layer == null) return null;
        if (source == null) source = new JsonObject();
        JsonElement type = ModelSource.loader(source);
        String loader = type == null ? "" : type.getAsString();
        var overrides = vanilla.getOverrides();
        switch (loader) {
            case "samidare:city_fixture": return JSON.fromJson(source, CityFixtureModel.Source.class).bake(model, baker, sprites, state, overrides);
            case "samidare:park_entrance": return JSON.fromJson(source, ParkEntranceModel.Source.class).bake(model, baker, sprites, state, overrides);
            case "samidare:urban_part": return new UrbanModel.Source(source.get("family").getAsString()).bake(model, baker, sprites, state, overrides);
        }
        var mesh = new SceneMesh(vanilla);
        if (layer == null) layer = net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock();
        if (loader.equals("neoforge:composite")) {
            var children = source.getAsJsonObject("children");
            Set<String> order = new LinkedHashSet<>();
            if (source.has("item_render_order")) for (var entry : source.getAsJsonArray("item_render_order")) order.add(entry.getAsString());
            order.addAll(children.keySet());
            for (String key : order) {
                var part = children.getAsJsonObject(key);
                if (part == null) continue;
                var parsed = CuboidModel.fromStream(new StringReader(vanillaPart(part)));
                ResolvedModel child = new ResolvedModel() {
                    public String debugName(){return model.debugName()+"/"+key;}
                    public UnbakedModel wrapped(){return parsed;}
                    public ResolvedModel parent(){return parsed.parent()==null?null:baker.getModel(parsed.parent());}
                };
                // Roof metal, wall infill and stair mitres are nested static meshes,
                // not element lists. Resolve each child's own atlas and rotation.
                var nested = ModelSource.loader(part);
                if (nested != null && "samidare:city_fixture".equals(nested.getAsString())) {
                    var sourcePart = JSON.fromJson(part, CityFixtureModel.Source.class);
                    if (!sourcePart.singleCell()) throw new IllegalArgumentException("Dynamic child: " + key);
                    var fixture = (CityFixtureModel) sourcePart.bake(child, baker, sprites, state, overrides);
                    var random = net.minecraft.util.RandomSource.create(42L);
                    for (var pass : java.util.List.of(net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock(), net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock(), net.minecraft.client.renderer.rendertype.RenderTypes.translucentMovingBlock())) {
                        for (var quad : fixture.getQuads(null, null, random, ModelData.EMPTY, pass)) {
                            mesh.add(pass, null, quad);
                        }
                    }
                } else {
                    elements(baker, mesh, child, part, state, sprites, layer(part, layer));
                }
            }
        } else if (loader.equals("neoforge:obj")) {
            obj(mesh, Identifier.parse(source.get("model").getAsString()), sprites, state, layer);
        } else if (loader.isEmpty() || loader.equals("neoforge:elements")) {
            elements(baker, mesh, model, source, state, sprites, layer);
        } else return null;
        return mesh.finish();
    }

    private static RenderType layer(JsonObject part, RenderType fallback) {
        JsonElement type = ModelSource.renderType(part);
        if (type == null) return fallback;
        return switch (type.getAsString()) {
            case "minecraft:translucent" -> net.minecraft.client.renderer.rendertype.RenderTypes.translucentMovingBlock();
            case "minecraft:cutout" -> net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock();
            case "minecraft:cutout_mipped" -> net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock();
            case "minecraft:solid" -> net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock();
            default -> fallback;
        };
    }
    private static Matrix4f centered(ModelState state) {
        return new Matrix4f().translation(.5f, .5f, .5f).mul(state.transformation().getMatrix()).translate(-.5f, -.5f, -.5f);
    }
    private static QuadTransformers transform(JsonElement element, ModelState state) {
        var rows = element.isJsonArray() ? element.getAsJsonArray() : element.getAsJsonObject().getAsJsonArray("matrix");
        var local = new Matrix4f();
        for (int y = 0; y < 3; y++) for (int x = 0; x < 4; x++) local.set(x, y, rows.get(y).getAsJsonArray().get(x).getAsFloat());
        var world = centered(state);
        return new QuadTransformers(new Matrix4f(world).mul(local).mul(world.invert()));
    }
    private static void elements(ModelBaker baker, SceneMesh mesh, ResolvedModel model, JsonObject json, ModelState state,
                                 Function<Material, TextureAtlasSprite> sprites, RenderType layer) {
        JsonElement localTransform = ModelSource.transform(json);
        var matrix = localTransform == null ? null : transform(localTransform, state);
        var elements = json.getAsJsonArray("elements");
        int index = 0;
        if (!(model.getTopGeometry() instanceof UnbakedCuboidGeometry geometry)) return;
        var slots = model.getTopTextureSlots();
        for (var element : geometry.elements()) {
            var faces = elements != null && index < elements.size() ? elements.get(index).getAsJsonObject().getAsJsonObject("faces") : null;
            index++;
            for (var entry : element.faces().entrySet()) {
                Direction dir = entry.getKey();
                var face = entry.getValue();
                var bakedMaterial = baker.materials().resolveSlot(slots, face.texture(), model);
                var sprite = bakedMaterial.sprite();
                var quad = SceneQuad.read(FaceBakery.bakeQuad(baker, element.from(), element.to(), face, bakedMaterial,
                        dir, state, element.rotation(), element.shade(), element.lightEmission()));
                var extra = faces == null || !faces.has(dir.getName()) ? null : faces.getAsJsonObject(dir.getName()).getAsJsonObject("neoforge_data");
                if (extra != null) {
                    int light = (GsonHelper.getAsInt(extra, "block_light", 0) << 4) | (GsonHelper.getAsInt(extra, "sky_light", 0) << 20);
                    int[] v = quad.getVertices();
                    for (int i = IQuadTransformer.UV2; i < v.length; i += IQuadTransformer.STRIDE) v[i] = light;
                    quad = new MeshQuad(v, quad.getTintIndex(), quad.getDirection(), sprite, quad.isShade(), GsonHelper.getAsBoolean(extra, "ambient_occlusion", true));
                }
                var cull = face.cullForDirection() == null ? null : Direction.rotate(state.transformation().getMatrix(), face.cullForDirection());
                mesh.add(layer, cull, matrix == null ? quad : matrix.process(quad));
            }
        }
    }

    private static BufferedReader reader(Identifier path) throws IOException {
        return Minecraft.getInstance().getResourceManager().openAsReader(path);
    }
    private static void obj(SceneMesh mesh, Identifier path, Function<Material, TextureAtlasSprite> sprites,
                            ModelState state, RenderType layer) {
        var positions = new ArrayList<Vector3f>();
        var normals = new ArrayList<Vector3f>();
        var coords = new ArrayList<Vector2f>();
        var materials = new HashMap<String, TextureAtlasSprite>();
        var rotation = new QuadTransformers(centered(state));
        TextureAtlasSprite sprite = null;
        try (var file = reader(path)) {
            for (String line; (line = file.readLine()) != null;) {
                var parts = line.trim().split("\\s+");
                switch (parts[0]) {
                    case "mtllib" -> {
                        String dir = path.getPath().substring(0, path.getPath().lastIndexOf('/') + 1);
                        try (var library = reader(Identifier.fromNamespaceAndPath(path.getNamespace(), dir + parts[1]))) {
                            String key = null;
                            for (String field; (field = library.readLine()) != null;) {
                                if (field.startsWith("newmtl ")) key = field.substring(7).trim();
                                if (field.startsWith("map_Kd ")) materials.put(key, sprites.apply(new Material(Identifier.parse(field.substring(7).trim()))));
                            }
                        }
                    }
                    case "usemtl" -> sprite = Objects.requireNonNull(materials.get(parts[1]), parts[1]);
                    case "v", "vn" -> (parts[0].equals("v") ? positions : normals).add(new Vector3f(Float.parseFloat(parts[1]),
                            Float.parseFloat(parts[2]), Float.parseFloat(parts[3])));
                    case "vt" -> coords.add(new Vector2f(Float.parseFloat(parts[1]), Float.parseFloat(parts[2])));
                    case "f" -> {
                        var face = new MeshBuilder4();
                        face.setSprite(sprite);
                        face.setHasAmbientOcclusion(false);
                        for (int i = 1; i <= 4; i++) {
                            var indices = parts[java.lang.Math.min(i, parts.length-1)].split("/");
                            var p = positions.get(Integer.parseInt(indices[0])-1);
                            var uv = coords.get(Integer.parseInt(indices[1])-1);
                            var normal = normals.get(Integer.parseInt(indices[2])-1);
                            if (i == 1) face.setDirection(Direction.getApproximateNearest(normal.x, normal.y, normal.z));
                            face.point(p.x,p.y,p.z).setColor(255,255,255,255).setUv(sprite.getU(uv.x), sprite.getV(uv.y))
                                .setNormal(normal.x,normal.y,normal.z);
                        }
                        mesh.add(layer, null, rotation.process(face.finish()));
                    }
                }
            }
        } catch (IOException error) { throw new UncheckedIOException("Loading " + path, error); }
    }
}
