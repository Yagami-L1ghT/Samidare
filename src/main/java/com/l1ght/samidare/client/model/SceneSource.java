package com.l1ght.samidare.client.model;

import com.google.gson.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.client.renderer.block.dispatch.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.*;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.resources.model.geometry.*;
import net.minecraft.client.resources.model.sprite.*;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.model.*;

/** Keep a real static collection for standard model consumers, and associate
 * each baked collection with the dynamic scene that produced it. Reloaded
 * collections remain usable while their world is still rendered. */
public final class SceneSource extends AbstractUnbakedModel {
    public record Context(TextureSlots slots, ItemTransforms getTransforms) {
        public Material getMaterial(String name){return slots.getMaterial(name);}
    }
    public interface Factory {
        SceneModel bake(Context context, ModelBaker baker, Function<Material,TextureAtlasSprite> sprites,
                        ModelState state, ItemOverrides overrides);
    }
    private static final Map<QuadCollection,SceneModel> baked = Collections.synchronizedMap(new WeakHashMap<>());
    private final Factory factory;
    public static UnbakedModelLoader<SceneSource> loader(BiFunction<JsonObject,JsonDeserializationContext,Factory> read){
        return (json,ctx)->new SceneSource(StandardModelParameters.parse(json,ctx),read.apply(json,ctx));
    }
    private SceneSource(StandardModelParameters params,Factory factory){super(params);this.factory=factory;}
    static SceneModel lookup(BlockStateModelPart part){
        return part instanceof SimpleModelWrapper simple ? baked.get(simple.quads()) : null;
    }
    @Override public UnbakedGeometry geometry(){return this::bake;}
    private QuadCollection bake(TextureSlots slots,ModelBaker baker,ModelState state,ModelDebugName owner){
        var transforms=owner instanceof ResolvedModel resolved?resolved.getTopTransforms():transforms();
        var model=factory.bake(new Context(slots,transforms==null?ItemTransforms.NO_TRANSFORMS:transforms),baker,
                m->baker.materials().get(m,owner).sprite(),state,ItemOverrides.EMPTY);
        var geometry=new QuadCollection.Builder();
        for(int i=0;i<7;i++){
            Direction side=i==6?null:Direction.from3DDataValue(i);
            for(var quad:model.getQuads(null,side,RandomSource.create(42))) {
                if(side==null)geometry.addUnculledFace(quad);else geometry.addCulledFace(side,quad);
            }
        }
        var collection=geometry.build();
        baked.put(collection,model);
        return collection;
    }
}
