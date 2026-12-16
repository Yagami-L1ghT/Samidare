package com.l1ght.samidare.client;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.l1ght.samidare.client.sra.RenderBudget;
import com.l1ght.samidare.court.CourtStore;
import com.l1ght.samidare.court.CourtStore.Stroke;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import static com.l1ght.samidare.court.CourtGeometry.*;
import static net.minecraftforge.client.model.IQuadTransformer.*;

/** Paint is baked into the terrain pass. One visible layer of paint even at intersections. */
final class CourtSurfaceModel extends BakedModelWrapper<BakedModel> {
    private record Tile(Cell cell,List<Stroke> strokes) {}
    private static final ModelProperty<Tile> TILE=new ModelProperty<>();
    private record Key(Tile tile,BakedQuad face) {}
    // POM shaders derive a rectangular UV window from mc_midTexCoord. Clipped floor polygons
    // make that window warp at every cut. Preserve the original quad under Iris, including when
    // the shader is toggled without refreshing the resource pack. The thin paint is height-biased
    // in terrain geometry only. No new material, block or per-frame draw call is needed.
    private static final float PAINT_LIFT = 1f/256f;
    private static final class Library {
        final boolean preserveFloor=ModList.get().isLoaded("iris") || ModList.get().isLoaded("oculus");
        final Cache<Stroke,Map<Cell,List<List<Point>>>> paths=CacheBuilder.newBuilder()
                .maximumWeight(RenderBudget.MASONRY_FACES/3).weigher((Stroke s,Map<Cell,List<List<Point>>> cells)->Math.max(1,cells.size())).build();
        final Cache<Key,List<BakedQuad>> meshes=CacheBuilder.newBuilder().maximumWeight(RenderBudget.MASONRY_FACES)
                .weigher((Key k,List<BakedQuad> v)->v.size()).build();
    }
    static void wrap(ModelEvent.ModifyBakingResult e) {
        TextureAtlasSprite white=null;
        var cache=new Library();
        e.getModels().replaceAll((id,model)->{
            if(!id.getNamespace().equals("samidare") || (id instanceof net.minecraft.client.resources.model.ModelResourceLocation location && location.getVariant().equals("inventory"))) return model;
            int h=CourtStore.height(id.getPath());
            return h==0 ? model : new CourtSurfaceModel(model,h,white,cache);
        });
    }
    private final int height;
    private volatile TextureAtlasSprite white;
    private final Library library;
    private CourtSurfaceModel(BakedModel base,int h,TextureAtlasSprite white,Library library) {
        super(base); height=h; this.white=white; this.library=library;
    }
    @Override public ModelData getModelData(BlockAndTintGetter region,BlockPos pos,BlockState state,ModelData input) {
        var data=super.getModelData(region,pos,state,input);
        var lines=CourtStore.at(Minecraft.getInstance().level,pos,height);
        return lines.isEmpty() ? data : data.derive().with(TILE,new Tile(new Cell(pos.getX(),pos.getZ()),lines)).build();
    }
    @Override public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource random,ModelData data,RenderType type) {
        var base=super.getQuads(state,side,random,data,type);
        var tile=data.get(TILE);
        if(tile==null || side!=null && side!=Direction.UP) return base;
        for(int i=0;i<base.size();i++) {
            var face=base.get(i);
            if(face.getDirection()!=Direction.UP || !top(face.getVertices())) continue;
            var extra=library.meshes.asMap().computeIfAbsent(new Key(tile,face),this::mesh);
            if(base.size()==1) return extra;
            var out=new ArrayList<>(base); out.remove(i); out.addAll(i,extra); return out;
        }
        return base;
    }
    private static float get(int[] v,int i) { return Float.intBitsToFloat(v[i]); }
    private boolean top(int[] vertices) {
        int corners=0;
        for(int i=POSITION;i<vertices.length;i+=STRIDE) {
            if(Math.abs(get(vertices,i+1)-height*.5)>.00001) return false;
            float x=get(vertices,i), z=get(vertices,i+2);
            if(Math.abs(x-Math.round(x))>.00001 || Math.abs(z-Math.round(z))>.00001) return false;
            corners |= 1<<((x>.5 ? 1 : 0)+(z>.5 ? 2 : 0));
        }
        return corners==15;
    }
    private List<BakedQuad> mesh(Key key) {
        if (white==null) white=Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(Tabletop.key("block/school/chalk"));
        var strips=new ArrayList<List<Point>>();
        for(var s:key.tile.strokes) {
            var cells=library.paths.asMap().computeIfAbsent(s,k->k.path().tiles(k.width()));
            strips.addAll(cells.getOrDefault(key.tile.cell,List.of()));
        }
        if(strips.isEmpty()) return List.of(key.face);
        var out=new ArrayList<BakedQuad>();
        if(library.preserveFloor) out.add(key.face);
        // A single clipped stripe is already inside this tile. Under POM the floor
        // stays whole, so there are no uncovered polygons to generate or discard.
        var faces=library.preserveFloor && strips.size()==1 ? List.of(new Face(strips.get(0),true)) : partition(strips);
        for(var f:faces) {
            if(library.preserveFloor && !f.paint()) continue;
            var p=new ArrayList<>(f.polygon()); Collections.reverse(p);
            for(int i=1;i+1<p.size();i+=2) {
                int[] v=key.face.getVertices().clone();
                for(int j=0;j<4;j++) {
                    var pt=p.get(j==0 ? 0 : Math.min(i+j-1,p.size()-1));
                    float x=(float)(Math.round(pt.x()*65536)/65536d),z=(float)(Math.round(pt.z()*65536)/65536d);
                    int k=j*STRIDE;
                    v[k+POSITION]=Float.floatToRawIntBits(x); v[k+POSITION+2]=Float.floatToRawIntBits(z);
                    for(int t=0;t<2;t++) {
                        float uv=f.paint() ? (t==0 ? white.getU(16f*(.05f+.90f*x)) : white.getV(16f*(.05f+.90f*z))) : uv(key.face.getVertices(),x,z,t);
                        v[k+UV0+t]=Float.floatToRawIntBits(uv);
                    }
                    if(f.paint()) {
                        v[k+COLOR]=-1;
                        if(library.preserveFloor) v[k+POSITION+1]=Float.floatToRawIntBits(height*.5f+PAINT_LIFT);
                    }
                }
                out.add(new BakedQuad(v,f.paint() ? -1 : key.face.getTintIndex(),Direction.UP,
                        f.paint() ? white : key.face.getSprite(),key.face.isShade(),key.face.hasAmbientOcclusion()));
            }
        }
        return List.copyOf(out);
    }
    // Bilinear interpolation preserves rotated and mirrored UVs, including the old directional half floor.
    private static float uv(int[] v,float x,float z,int t) {
        double value=0;
        for(int i=0;i<v.length;i+=STRIDE) value+=get(v,i+UV0+t)*(get(v,i+POSITION)>.5 ? x : 1-x)*(double)(get(v,i+POSITION+2)>.5 ? z : 1-z);
        return (float)value;
    }
}
