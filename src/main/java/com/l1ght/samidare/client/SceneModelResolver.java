package com.l1ght.samidare.client;

import com.google.gson.JsonParser;
import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.client.model.ModelSource;
import com.mojang.logging.LogUtils;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Keep Samidare's own composite and fixture payloads out of shared model deserializers. */
final class SceneModelResolver {
    private static final String ROOT = "/META-INF/samidare/geometry/";
    private static final ResourceLocation PHASE = ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "scene_geometry");

    private SceneModelResolver() {}

    static void register() {
        // Only the path set survives a reload. In particular, never retain models, sprites or the old manager here.
        final Set<String> paths;
        try (var index = reader("index.txt")) {
            paths = index.lines().collect(Collectors.toUnmodifiableSet());
        } catch (IOException failure) {
            throw new IllegalStateException("Missing Samidare scene model index", failure);
        }
        PreparableModelLoadingPlugin.<ResourceManager>register(
                (manager, executor) -> CompletableFuture.completedFuture(manager), (manager, context) -> {
                    var resolvers = context.resolveModel();
                    resolvers.addPhaseOrdering(PHASE, Event.DEFAULT_PHASE);
                    resolvers.register(PHASE, request -> {
                        var id = request.id();
                        if (!Samidare.MOD_ID.equals(id.getNamespace()) || !paths.contains(id.getPath())) return null;
                        return resolve(manager, id);
                    });
                });
    }

    private static BlockModel resolve(ResourceManager manager, ResourceLocation id) {
        var resource = manager.getResource(id.withPrefix("models/").withSuffix(".json"));
        // An ordinary pack can replace a whole model, or just its textures. Never take over the former.
        if (resource.isEmpty() || !Samidare.MOD_ID.equals(resource.get().sourcePackId())) return null;
        try (var shell = resource.get().openAsReader(); var geometry = reader(id.getPath() + ".json")) {
            var model = BlockModel.fromStream(shell);
            model.name = id.toString();
            ((ModelSource) model).samidare$setJson(JsonParser.parseReader(geometry).getAsJsonObject());
            return model;
        } catch (IOException | RuntimeException failure) {
            LogUtils.getLogger().warn("Cannot read Samidare scene model {}; falling back to pack resolution", id, failure);
            return null;
        }
    }

    private static BufferedReader reader(String name) throws IOException {
        var stream = SceneModelResolver.class.getResourceAsStream(ROOT + name);
        if (stream == null) throw new IOException("Absent geometry resource: " + name);
        return new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }
}
