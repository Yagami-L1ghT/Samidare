package com.l1ght.samidare.client;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.l1ght.samidare.tabletop.SurfaceDevices;
import com.l1ght.samidare.tabletop.SurfaceStore;
import com.l1ght.samidare.tabletop.Tabletop;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import static net.minecraftforge.client.model.IQuadTransformer.*;

/** Resolves tabletop geometry during terrain meshing. Nothing here runs once per piece per frame. */
final class TabletopModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Layers> CONTENT = new ModelProperty<>();
    private static final ModelProperty<Float> OFFSET = new ModelProperty<>();
    private static final String SODA = "heisei_futurism/cube/aero_soda_glass";
    private record Layers(Map<RenderType,List<BakedQuad>> byType,ChunkRenderTypeSet types,List<BakedQuad> all) {}
    static net.minecraft.resources.ResourceLocation model(String name) {
        return (Tabletop.key("block/"+name));
    }
    static void register(ModelEvent.RegisterAdditional event) {
        event.register(model(SODA));
        for (var f:Tabletop.FAMILIES.values()) if (!f.furniture())
            for (var view:f.views()) event.register(model(view.modelPath()));
    }
    static void wrap(ModelEvent.ModifyBakingResult event) {
        TextureAtlasSprite atlas=null;
        var models=new HashMap<String,BakedModel>();
        models.put(SODA,event.getModels().get(model(SODA)));
        for (var f:Tabletop.FAMILIES.values()) if (!f.furniture()) for (var view:f.views()) {
            models.put(view.model(),Objects.requireNonNull(event.getModels().get(model(view.modelPath())),view.model()));
        }
        var library=new Library(Map.copyOf(models),atlas);
        event.getModels().replaceAll((key,baked)->{
            String id=key.getPath();
            if (!key.getNamespace().equals("samidare") || (key instanceof net.minecraft.client.resources.model.ModelResourceLocation k && k.getVariant().equals("inventory")) || !Tabletop.managed(id)
                    || id.equals("build_laptop") || id.equals(Tabletop.SODA)) return baked;
            return new TabletopModel(baked,library,Tabletop.isSmall(id),Tabletop.DEVICES.contains(id));
        });
    }
    private final Library library;
    private final boolean standalone,device;
    private TabletopModel(BakedModel original,Library library,boolean standalone,boolean device) {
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
    @Override public ChunkRenderTypeSet getRenderTypes(BlockState state,RandomSource random,ModelData data) {
        Layers layers=data.get(CONTENT);
        if (layers==null) return super.getRenderTypes(state,random,data);
        return standalone?layers.types:ChunkRenderTypeSet.union(layers.types,super.getRenderTypes(state,random,data));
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
        final Map<String,BakedModel> models;
        volatile TextureAtlasSprite numbers;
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
        Library(Map<String,BakedModel> models,TextureAtlasSprite numbers) { this.models=models; this.numbers=numbers; }
        Layers bake(SurfaceStore.Geometry geometry) {
            if (numbers==null) numbers=net.minecraft.client.Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(Tabletop.key("block/tabletop/number_faces"));
            var out=new IdentityHashMap<RenderType,List<BakedQuad>>();
            var random=RandomSource.create(42);
            for (var part:geometry.parts()) {
                var p=part.piece();
                var model=models.get(p.soda()?SODA:p.family().view(p.view()).model());
                var s=BuiltInRegistries.BLOCK.get(Tabletop.key(p.id())).defaultBlockState();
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
            return new Layers(Map.copyOf(out),ChunkRenderTypeSet.of(out.keySet()),out.values().stream().flatMap(List::stream).toList());
        }
    }
    static BakedQuad rotatePreview(BakedQuad q,int turns) { return transform(q,turns,0,0,0,null,null); }
    private static BakedQuad transform(BakedQuad q,int turns,float dx,float dy,float dz,String number,TextureAtlasSprite atlas) {
        int[] v=q.getVertices().clone();
        var side=q.getDirection(); var sprite=q.getSprite();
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
                v[j+UV0]=Float.floatToRawIntBits(atlas.getU(16f*((idx%16)*32+(right?28:4))/512f));
                v[j+UV0+1]=Float.floatToRawIntBits(atlas.getV(16f*((idx/16)*32+(y>.12f?7:25))/256f));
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
                int rx=net.minecraft.util.Mth.clamp(Math.round((nx-nz)*diagonal),-127,127);
                int rz=net.minecraft.util.Mth.clamp(Math.round((nx+nz)*diagonal),-127,127);
                v[j+NORMAL]=(n&0xff00ff00) | (rx&255) | ((rz&255)<<16);
            }
            v[k]=Float.floatToRawIntBits(x+dx); v[k+1]=Float.floatToRawIntBits(y+dy); v[k+2]=Float.floatToRawIntBits(z+dz);
        }
        if (side.getAxis().isHorizontal()) for(int t=0;t<(turns&3);t++) side=side.getClockWise();
        return new BakedQuad(v,q.getTintIndex(),side,sprite,q.isShade(),q.hasAmbientOcclusion());
    }
}
