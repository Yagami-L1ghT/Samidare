package com.l1ght.samidare.client.model;

import java.util.*;
import java.util.function.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.*;

/** Work on a single reload's mutable BakingResult. Never use last reload's
 * ModelManager inside ModifyBakingResult. Preserve both native range dispatches. */
public final class SceneBake261 {
    @FunctionalInterface public interface Register { void register(ModelIdentifier id); }
    public record Bake(Map<ModelIdentifier,SceneModel> getModels,Function<Identifier,TextureAtlasSprite> getTextureGetter) {}
    private static volatile Map<ModelIdentifier,StandaloneModelKey<SceneModel>> extras = Map.of();
    private static volatile Map<ModelIdentifier,SceneModel> published=Map.of();
    public static boolean missing(SceneModel model) {
        if (model == null) return true;
        var sprite = model.getParticleIcon();
        return sprite == null || sprite.contents().name().equals(net.minecraft.client.renderer.texture.MissingTextureAtlasSprite.getLocation());
    }
    public static SceneModel get(ModelIdentifier id){return Objects.requireNonNull(published.get(id),id::toString);}
    public static SceneModel block(BlockState state){return Vanilla261.wrap(Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state));}
    public static void register(ModelEvent.RegisterStandalone event, Consumer<Register> catalog){
        var keys=new LinkedHashMap<ModelIdentifier,StandaloneModelKey<SceneModel>>();
        Register collect=id->keys.computeIfAbsent(id,x->new StandaloneModelKey<>(x::toString));
        catalog.accept(collect);
        for(var key:BuiltInRegistries.ITEM.keySet()){
            if(key.getNamespace().equals("samidare") && BuiltInRegistries.BLOCK.containsKey(key) && !key.getPath().equals("build_tablet")&&!key.getPath().equals("konbini_shelf"))
                collect.register(new ModelIdentifier(key,"inventory"));
        }
        keys.forEach((key,handle)->{
            var id=key.variant().equals("inventory") ? key.id().withPrefix("item/") : key.id();
            event.register(handle,new SimpleUnbakedStandaloneModel<>(id,(source,baker)->{
                var part=SimpleModelWrapper.bake(baker,source,BlockModelRotation.IDENTITY);
                var scene=SceneSource.lookup(part);
                if(scene!=null)return scene;
                return new Vanilla261(new SingleVariant(part),source.getTopTransforms(),source.getTopGuiLight().lightLikeBlock());
            }));
        });
        extras=Map.copyOf(keys);
    }
    public static void decorate(ModelEvent.ModifyBakingResult event,Consumer<Bake> decorator){
        var result=event.getBakingResult();
        var views=new LinkedHashMap<ModelIdentifier,SceneModel>();
        extras.forEach((id,key)->views.put(id,result.standaloneModels().get(key)));
        var shared=new IdentityHashMap<BlockStateModel,SceneModel>();
        for(var entry:result.blockStateModels().entrySet()){
            var s=entry.getKey();var id=BuiltInRegistries.BLOCK.getKey(s.getBlock());
            if(id.getNamespace().equals("samidare"))views.put(ModelIdentifier.stateToModelLocation(id,s),shared.computeIfAbsent(entry.getValue(),Vanilla261::wrap));
        }
        decorator.accept(new Bake(views,event.getTextureGetter()));
        for(var entry:views.entrySet()){
            var key=entry.getKey();var scene=entry.getValue();
            if(key.state()!=null){
                var base=result.blockStateModels().get(key.state());
                if(base!=null)result.blockStateModels().put(key.state(),new Terrain261(scene,key.state(),base.materialFlags()));
            }else if(key.variant().equals("inventory")&&!(scene instanceof Vanilla261)&&result.itemStackModels().containsKey(key.id())){
                result.itemStackModels().put(key.id(),new Held261(scene));
            }
        }
        views.keySet().removeIf(id->id.state()!=null);
        // Publishing is deferred until resources are actually applied on the client thread.
        synchronized (pending){pending.put(result.standaloneModels().get(extras.values().iterator().next()),Map.copyOf(views));}
    }
    private static final Map<SceneModel,Map<ModelIdentifier,SceneModel>> pending=new IdentityHashMap<>();
    public static void apply(ModelEvent.BakingCompleted event){
        var key=event.getModelManager().getStandaloneModel(extras.values().iterator().next());
        synchronized (pending){published=Objects.requireNonNull(pending.remove(key),"Missing Samidare model reload");pending.clear();}
    }
}
