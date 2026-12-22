package com.l1ght.samidare.client.model;

import com.l1ght.samidare.client.SamidareClient;
import net.fabricmc.fabric.api.client.model.loading.v1.*;
import net.minecraft.client.renderer.block.dispatch.*;
import net.minecraft.client.resources.model.*;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3fc;
import java.util.*;

/** 26.1 separates item, standalone and terrain models. Assemble one temporary view for the 0.1.8 decorators. */
public final class SceneBake261 implements ModelBaker,ModelBaker.Interner {
    private static volatile Set<ModelIdentifier> extras=Set.of();
    private static volatile Map<ModelIdentifier,SceneModel> published=Map.of();
    private final Map<Identifier,ResolvedModel> sources;
    private final ResolvedModel missing;
    private final MaterialBaker materials;
    private final ModelBakery.BakingResult result;
    private final Map<SharedOperationKey<?>,Object> cache=new HashMap<>();
    private final Map<BakedQuad.MaterialInfo,BakedQuad.MaterialInfo> infos=new HashMap<>();
    private final Map<Vector3fc,Vector3fc> vectors=new HashMap<>();
    public SceneBake261(Map<Identifier,ResolvedModel> sources,ResolvedModel missing,MaterialBaker materials,ModelBakery.BakingResult result){
        this.sources=sources;this.missing=missing;this.materials=materials;this.result=result;
    }
    public static void register(ModelLoadingPlugin.Context context,java.util.function.Consumer<ModelEvent.RegisterAdditional> catalog){
        Set<ModelIdentifier> ids=new LinkedHashSet<>();catalog.accept(ids::add);extras=Set.copyOf(ids);
    }
    // Parent references inside the private composite payload are not visible to
    // the vanilla dependency walker. Keep only IDs, never an atlas or baker.
    private static final List<Identifier> inlineParents = loadInlineParents();
    private static List<Identifier> loadInlineParents() {
        var in = SceneBake261.class.getResourceAsStream("/META-INF/samidare/geometry/parents.txt");
        if (in == null) throw new IllegalStateException("Missing composite parent index");
        try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8))) {
            return reader.lines().filter(s -> !s.isBlank()).map(Identifier::parse).toList();
        } catch (java.io.IOException ex) {throw new java.io.UncheckedIOException(ex);}
    }
    public static void resolveMovingParts(ResolvableModel.Resolver resolver) {
        for (var id : extras) resolver.markDependency(id.id());
        inlineParents.forEach(resolver::markDependency);
    }
    public static SceneModel get(ModelIdentifier id){return Objects.requireNonNull(published.get(id),id::toString);}
    public static SceneModel block(BlockState state){
        return Vanilla261.wrap(net.minecraft.client.Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state));
    }
    public ResolvedModel getModel(Identifier id){return sources.getOrDefault(id,missing);}
    public BlockStateModelPart missingBlockModelPart(){return result.missingModels().blockPart();}
    public MaterialBaker materials(){return materials;}
    public Interner interner(){return this;}
    public Vector3fc vector(Vector3fc v){return vectors.computeIfAbsent(v,k->k);}
    public BakedQuad.MaterialInfo materialInfo(BakedQuad.MaterialInfo info){return infos.computeIfAbsent(info,k->k);}
    @SuppressWarnings("unchecked") public <T>T compute(SharedOperationKey<T> key){
        var value=cache.get(key);if(value==null){value=key.compute(this);cache.put(key,value);}return (T)value;
    }
    private static volatile SceneModel fallback;
    public static SceneModel missingView(){return fallback;}
    private SceneModel standalone(Identifier id){
        if(getModel(id)==missing)return fallback;
        var source=getModel(id);var part=SimpleModelWrapper.bake(this,id,BlockModelRotation.IDENTITY);
        if(part instanceof Terrain261.Part scene)return scene.model();
        return new Vanilla261(new SingleVariant(part),source.getTopTransforms(),source.getTopGuiLight().lightLikeBlock());
    }
    public ModelBakery.BakingResult decorate(){
        fallback=Vanilla261.wrap(new SingleVariant(missingBlockModelPart()));
        var models=new LinkedHashMap<ModelIdentifier,SceneModel>();
        for(var id:extras)models.put(id,standalone(id.id()));
        for(var entry:result.blockStateModels().entrySet()){
            var state=entry.getKey();var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if(id.getNamespace().equals("samidare"))models.put(ModelIdentifier.stateToModelLocation(id,state),Vanilla261.wrap(entry.getValue()));
        }
        for(var id:result.itemStackModels().keySet()){
            // Pure items use the item atlas and must keep their native item baker.
            if(!id.getNamespace().equals("samidare") || !BuiltInRegistries.BLOCK.containsKey(id))continue;
            var key=id.withPrefix("item/");
            if(sources.containsKey(key))models.put(new ModelIdentifier(id,"inventory"),standalone(key));
        }
        SamidareClient.floorModels(new ModelEvent.ModifyBakingResult(models,m->materials.get(m,()->"samidare:floor").sprite()));
        var view=new HashMap<ModelIdentifier,SceneModel>();
        for(var entry:models.entrySet()){
            var key=entry.getKey();var scene=entry.getValue();
            if(key.state()!=null){
                var original=result.blockStateModels().get(key.state());
                if(original!=null)result.blockStateModels().put(key.state(),new Terrain261(scene,key.state(),original.materialFlags()));
            }else{
                view.put(key,scene);
                // These two definitions use native range_dispatch. Do not replace their predicate tree.
                if(key.variant().equals("inventory") && !(scene instanceof Vanilla261)
                    && !Set.of("build_tablet","konbini_shelf").contains(key.id().getPath()))
                    result.itemStackModels().put(key.id(),new Held261(scene));
            }
        }
        published=Map.copyOf(view);return result;
    }
}
