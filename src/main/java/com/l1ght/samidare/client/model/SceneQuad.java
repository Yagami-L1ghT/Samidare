package com.l1ght.samidare.client.model;

import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import static com.l1ght.samidare.client.model.IQuadTransformer.*;

/** Authored mesh intermediate: 26.1's final BakedQuad cannot store vertex color, smooth normals or per-vertex light. */
public class SceneQuad {
    private final int[] data;
    private final int tint;
    private final Direction face;
    private final TextureAtlasSprite sprite;
    private final boolean shade;
    private BakedQuad source;

    public SceneQuad(int[] data, int tint, Direction face, TextureAtlasSprite sprite, boolean shade) {
        if (data.length != STRIDE * 4) throw new IllegalArgumentException("Expected 4 scene vertices");
        this.data = data; this.tint = tint; this.face = face; this.sprite = sprite; this.shade = shade;
    }
    public static SceneQuad read(BakedQuad q) {
        var material=q.materialInfo();
        var v=new int[STRIDE*4];
        var normal=q.direction().getUnitVec3f();
        for(int i=0;i<4;i++) {
            int j=i*STRIDE;
            var p=q.position(i);
            v[j]=Float.floatToRawIntBits(p.x()); v[j+1]=Float.floatToRawIntBits(p.y()); v[j+2]=Float.floatToRawIntBits(p.z());
            v[j+COLOR]=-1;
            v[j+UV0]=Float.floatToRawIntBits(UVPair.unpackU(q.packedUV(i)));
            v[j+UV0+1]=Float.floatToRawIntBits(UVPair.unpackV(q.packedUV(i)));
            v[j+UV2]=material.lightEmission()*0x100010;
            v[j+NORMAL]=MeshBuilder4.packed(normal.x(),normal.y(),normal.z());
        }
        var result=new SceneQuad(v,material.tintIndex(),q.direction(),material.sprite(),material.shade());
        result.source=q;
        return result;
    }
    public int[] getVertices(){return data;}
    public int getTintIndex(){return tint;}
    public boolean isTinted(){return tint>=0;}
    public Direction getDirection(){return face;}
    public TextureAtlasSprite getSprite(){return sprite;}
    public boolean isShade(){return shade;}
    private float f(int index){return Float.intBitsToFloat(data[index]);}
    private Vector3fc pos(int i){int j=i*STRIDE;return new Vector3f(f(j),f(j+1),f(j+2));}
    private long uv(int i){int j=i*STRIDE+UV0;return UVPair.pack(f(j),f(j+1));}
    public static RenderType type(ChunkSectionLayer layer){
        return switch (layer) {
            case SOLID -> RenderTypes.solidMovingBlock();
            case CUTOUT -> RenderTypes.cutoutMovingBlock();
            case TRANSLUCENT -> RenderTypes.translucentMovingBlock();
        };
    }
    public static ChunkSectionLayer layer(RenderType type){
        if(type==RenderTypes.translucentMovingBlock() || type==Sheets.translucentBlockSheet()
            || type==Sheets.translucentItemSheet() || type==Sheets.translucentBlockItemSheet()) return ChunkSectionLayer.TRANSLUCENT;
        return type==RenderTypes.solidMovingBlock()?ChunkSectionLayer.SOLID:ChunkSectionLayer.CUTOUT;
    }
    public BakedQuad bake(RenderType type){
        if(source!=null && (type==null || layer(type)==source.materialInfo().layer()))return source;
        var layer=type==null?ChunkSectionLayer.byTransparency(sprite.transparency()):layer(type);
        boolean transparent=layer==ChunkSectionLayer.TRANSLUCENT;
        boolean item=sprite.atlasLocation().getPath().endsWith("items.png");
        RenderType render=item?(transparent?Sheets.translucentItemSheet():Sheets.cutoutItemSheet()):
                (transparent?Sheets.translucentBlockItemSheet():Sheets.cutoutBlockItemSheet());
        int light=(data[UV2]>>>4)&15;
        return new BakedQuad(pos(0),pos(1),pos(2),pos(3),uv(0),uv(1),uv(2),uv(3),face,
                new BakedQuad.MaterialInfo(sprite,layer,render,tint,shade,light));
    }
}
