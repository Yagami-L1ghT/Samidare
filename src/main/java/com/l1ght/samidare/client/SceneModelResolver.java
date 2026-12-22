package com.l1ght.samidare.client;

import com.google.gson.*;
import com.l1ght.samidare.client.model.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.minecraft.client.resources.model.cuboid.CuboidModel;
import net.minecraft.server.packs.resources.ResourceManager;

/** Load custom keys only on Samidare models. Respect pack replacement, including public headers. */
final class SceneModelResolver {
    private static final String ROOT="/META-INF/samidare/geometry/";
    private static BufferedReader reader(String path) throws IOException {
        var in=SceneModelResolver.class.getResourceAsStream(ROOT+path);
        if(in==null)throw new IOException("Missing private model: "+path);
        return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
    }
    static void register(){
        final Set<String> paths;
        try(var index=reader("index.txt")){paths=index.lines().collect(Collectors.toUnmodifiableSet());}
        catch(IOException ex){throw new UncheckedIOException(ex);}
        PreparableModelLoadingPlugin.<ResourceManager>register((manager,executor)->CompletableFuture.completedFuture(manager.resourceManager()),
                (manager,ctx)->ctx.modifyModelOnLoad().register((model,load)->{
            var id=load.id();
            if(!id.getNamespace().equals("samidare") || !(model instanceof CuboidModel))return model;
            var file=manager.getResource(id.withPrefix("models/").withSuffix(".json"));
            if(file.isEmpty())return model;
            var resource=file.get();
            boolean payload=paths.contains(id.getPath()) && "samidare".equals(resource.sourcePackId());
            try(var stream=payload?reader(id.getPath()+".json"):resource.openAsReader()){
                var root=JsonParser.parseReader(stream).getAsJsonObject();
                if(ModelSource.loader(root)!=null || ModelSource.renderType(root)!=null || hasFaceData(root))
                    ((ModelSource)(Object)model).samidare$setJson(root);
            }catch(IOException ex){throw new UncheckedIOException("Reading scene "+id,ex);}
            return model;
        }));
    }
    private static boolean hasFaceData(JsonObject root){
        if(!root.has("elements"))return false;
        for(var element:root.getAsJsonArray("elements")){
            var faces=element.getAsJsonObject().getAsJsonObject("faces");
            if(faces!=null)for(var face:faces.entrySet())if(face.getValue().getAsJsonObject().has("neoforge_data"))return true;
        }
        return false;
    }
}
