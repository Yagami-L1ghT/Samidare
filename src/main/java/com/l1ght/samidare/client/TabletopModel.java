package com.l1ght.samidare.client;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.l1ght.samidare.tabletop.SurfaceDevices;
import com.l1ght.samidare.tabletop.SurfaceStore;
import com.l1ght.samidare.tabletop.Tabletop;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import com.l1ght.samidare.client.model.SceneModel;
import net.minecraft.client.resources.model.sprite.Material;
import com.l1ght.samidare.client.model.ModelIdentifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import com.l1ght.samidare.client.model.SceneLayers;
import net.neoforged.neoforge.client.event.ModelEvent;
import com.l1ght.samidare.client.model.SceneDecorator;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import static com.l1ght.samidare.client.model.Quad261.*;

/** Resolves tabletop geometry during terrain meshing. Nothing here runs once per piece per frame. */
final class TabletopModel extends SceneDecorator<SceneModel> {
    private static final ModelProperty<Layers> CONTENT = new ModelProperty<>();
    private static final ModelProperty<Float> OFFSET = new ModelProperty<>();
    private static final String SODA = "heisei_futurism/cube/aero_soda_glass";
    private record Layers(Map<RenderType,List<BakedQuad>> byType,SceneLayers types,List<BakedQuad> all) {}
    static ModelIdentifier model(String name) {
        return ModelIdentifier.standalone(Tabletop.key("block/"+name));
    }
    static void register(com.l1ght.samidare.client.model.SceneBake261.Register event) {
        event.register(model(SODA));
        for (var f:Tabletop.FAMILIES.values()) if (!f.furniture())
            for (var view:f.views()) event.register(model(view.modelPath()));
    }
    static void wrap(com.l1ght.samidare.client.model.SceneBake261.Bake event) {
        var atlas=event.getTextureGetter().apply(Tabletop.key("block/tabletop/number_faces"));
        var models=new HashMap<String,SceneModel>();
        models.put(SODA,event.getModels().get(model(SODA)));
        for (var f:Tabletop.FAMILIES.values()) if (!f.furniture()) for (var view:f.views()) {
            models.put(view.model(),Objects.requireNonNull(event.getModels().get(model(view.modelPath())),view.model()));
        }
        var library=new Library(Map.copyOf(models),atlas);
        event.getModels().replaceAll((key,baked)->{
            String id=key.id().getPath();
            if (!key.id().getNamespace().equals("samidare") || key.variant().equals("inventory") || !Tabletop.managed(id)
                    || id.equals("build_laptop") || id.equals(Tabletop.SODA)) return baked;
            return new TabletopModel(baked,library,Tabletop.isSmall(id),Tabletop.DEVICES.contains(id));
        });
    }
    private final Library library;
    private final boolean standalone,device;
    private TabletopModel(SceneModel original,Library library,boolean standalone,boolean device) {
        super(original); this.library=library; this.standalone=standalone; this.device=device;
    }
    ModelData previewData(BlockState state) {
        var tray = library.defaults.computeIfAbsent(state, SurfaceStore::standalone);
        var layers = library.cache.asMap().computeIfAbsent(tray.geometry(state), library::bake);
        return ModelData.builder().with(CONTENT, layers).build();
    }
    @Override public ModelData getModelData(BlockAndTintGetter region,BlockPos pos,BlockState state,ModelData input) {
        var data=super.getModelData(region,pos,state,input);
        if (device) {
            float dy=(float)SurfaceDevices.offset(state,region,pos);
            if(dy!=0)data=data.derive().with(OFFSET,dy).build();
            if(!Tabletop.isTable(state))return data;
        }
        // RenderChunkRegion and Sodium's world slice do not expose attachments. getChunkNow never loads a chunk.
        var tray=SurfaceStore.read(Minecraft.getInstance().level,pos,state);
        if (tray==null && standalone) tray=library.defaults.computeIfAbsent(state,SurfaceStore::standalone);
        if (tray==null) return data;
        var geometry=tray.geometry(state,region,pos);
        if (geometry.parts().isEmpty()) return data;
        var layers=library.cache.asMap().computeIfAbsent(geometry,library::bake);
        return data.derive().with(CONTENT,layers).build();
    }
    @Override public SceneLayers getRenderTypes(BlockState state,RandomSource random,ModelData data) {
        Layers layers=data.get(CONTENT);
        if (layers==null) return super.getRenderTypes(state,random,data);
        return standalone?layers.types:SceneLayers.union(layers.types,super.getRenderTypes(state,random,data));
    }
    @Override public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource random,ModelData data,RenderType type) {
        Layers layers=data.get(CONTENT);
        if (layers==null) {
            var base=super.getQuads(state,side,random,data,type);
            var dy=data.get(OFFSET);
            if (dy==null || base.isEmpty()) return base;
            return library.shift(base,dy);
        }
        List<BakedQuad> extra=side!=null ? List.of() : type==null ? layers.all : layers.byType.getOrDefault(type,List.of());
        if (standalone || type!=null && !super.getRenderTypes(state,random,data).contains(type)) return extra;
        var base=super.getQuads(state,side,random,data,type);
        var dy=data.get(OFFSET);
        if(dy!=null&&!base.isEmpty())base=library.shift(base,dy);
        if (extra.isEmpty()) return base;
        if (base.isEmpty()) return extra;
        var joined=new ArrayList<>(base); joined.addAll(extra); return joined;
    }
    // Per-bake generation. Entries disappear when their chunk/old tray is released. Bound retained vertices too.
    private static final class Library {
        final Map<String,SceneModel> models;
        final TextureAtlasSprite numbers;
        final Map<BlockState,SurfaceStore.Tray> defaults=new java.util.concurrent.ConcurrentHashMap<>();
        // Split the existing budget, never increase it. Snapshot the list because a renderer
        // can reuse a mutable output buffer; baked quads themselves are immutable.
        private record Shift(List<BakedQuad> faces,float dy) {}
        private static final int BUDGET = com.l1ght.samidare.client.sra.RenderBudget.TABLETOP_FACES;
        private final Cache<Shift,List<BakedQuad>> shifted=CacheBuilder.newBuilder().maximumWeight(BUDGET/4)
                .weigher((Shift k,List<BakedQuad> v)->v.size()).build();
        List<BakedQuad> shift(List<BakedQuad> base,float dy){
            var key=new Shift(List.copyOf(base),dy);
            return shifted.asMap().computeIfAbsent(key,k -> k.faces.stream().map(q->transform(q,0,0,k.dy,0,null,null)).toList());
        }
        final Cache<SurfaceStore.Geometry,Layers> cache=CacheBuilder.newBuilder().weakKeys().maximumWeight(BUDGET-BUDGET/4)
                .weigher((SurfaceStore.Geometry k,Layers v)->Math.max(1,v.all.size())).build();
        Library(Map<String,SceneModel> models,TextureAtlasSprite numbers) { this.models=models; this.numbers=numbers; }
        Layers bake(SurfaceStore.Geometry geometry) {
            var out=new IdentityHashMap<RenderType,List<BakedQuad>>();
            var random=RandomSource.create(42);
            for (var part:geometry.parts()) {
                var p=part.piece();
                var model=models.get(p.soda()?SODA:p.family().view(p.view()).model());
                var s=BuiltInRegistries.BLOCK.getValue(Tabletop.key(p.id())).defaultBlockState();
                for (var layer:model.getRenderTypes(s,random,ModelData.EMPTY)) {
                    var faces=out.computeIfAbsent(layer,ignored->new ArrayList<>());
                    // Standalone files have no cull faces; also accept resource packs with directional faces.
                    for (int d=-1;d<6;d++) for (var q:model.getQuads(s,d<0?null:Direction.from3DDataValue(d),random,ModelData.EMPTY,layer)) {
                        faces.add(transform(q,p.turn(),(p.x()-16)/32f,(float)((part.height()-p.base())/16),(p.z()-16)/32f,
                                p.number().isEmpty()?null:p.number(),numbers));
                    }
                }
            }
            out.replaceAll((layer,quads)->List.copyOf(quads));
            return new Layers(Map.copyOf(out),SceneLayers.of(out.keySet()),out.values().stream().flatMap(List::stream).toList());
        }
    }
    static BakedQuad rotatePreview(BakedQuad q,int turns) { return transform(q,turns,0,0,0,null,null); }
    private static BakedQuad transform(BakedQuad q,int turns,float dx,float dy,float dz,String number,TextureAtlasSprite atlas) {
        int[] v=com.l1ght.samidare.client.model.Quad261.unpack(q);
        var side=q.direction(); var sprite=q.materialInfo().sprite();
        boolean sign=number!=null && side.getAxis()==Direction.Axis.Z;
        if (sign) {
            for (int i=0;i<4;i++) {
                int j=i*STRIDE+POSITION;
                float x=Float.intBitsToFloat(v[j])*16, y=Float.intBitsToFloat(v[j+1])*16;
                sign &= Math.abs(Math.abs(x-8)-1.5)<.001 && Math.abs(Math.abs(y-1.875)-1.125)<.001;
            }
        }
        if (sign) sprite=atlas;
        for (int i=0;i<4;i++) {
            int j=i*STRIDE, k=j+POSITION;
            float x=Float.intBitsToFloat(v[k]), y=Float.intBitsToFloat(v[k+1]), z=Float.intBitsToFloat(v[k+2]);
            if (sign) {
                int idx=(number.length()==2?10:0)+Integer.parseInt(number);
                boolean right=side==Direction.NORTH ? x<.5f : x>.5f;
                v[j+UV0]=Float.floatToRawIntBits(atlas.getU(((idx%16)*32+(right?28:4))/512f));
                v[j+UV0+1]=Float.floatToRawIntBits(atlas.getV(((idx/16)*32+(y>.12f?7:25))/256f));
            }
            for (int t=0;t<(turns&3);t++) {
                float old=x; x=1-z; z=old;
                int n=v[j+NORMAL];
                v[j+NORMAL]=(n&0xff00ff00) | ((-(byte)(n>>16))&255) | ((n&255)<<16);
            }
            if ((turns&4)!=0) {
                final float diagonal=.70710677f;
                float old=x;
                x=.5f+(x-z)*diagonal;
                z=.5f+(old+z-1)*diagonal;
                int n=v[j+NORMAL], nx=(byte)n, nz=(byte)(n>>16);
                int rx=Math.clamp(Math.round((nx-nz)*diagonal),-127,127);
                int rz=Math.clamp(Math.round((nx+nz)*diagonal),-127,127);
                v[j+NORMAL]=(n&0xff00ff00) | (rx&255) | ((rz&255)<<16);
            }
            v[k]=Float.floatToRawIntBits(x+dx); v[k+1]=Float.floatToRawIntBits(y+dy); v[k+2]=Float.floatToRawIntBits(z+dz);
        }
        if (side.getAxis().isHorizontal()) for(int t=0;t<(turns&3);t++) side=side.getClockWise();
        return com.l1ght.samidare.client.model.Quad261.bake(q, v,q.materialInfo().tintIndex(),side,sprite,q.materialInfo().shade(),q.materialInfo().ambientOcclusion());
    }
}
