package com.l1ght.samidare.client.model;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/** Writes one four-vertex terrain face, including packed block light and normals. */
public final class MeshBuilder4 implements IQuadTransformer {
    private final int[] v = new int[STRIDE * 4];
    private int at = -STRIDE;
    private Direction direction;
    private TextureAtlasSprite sprite;
    private int tint = -1;
    private boolean shade = true, ambient = true;
    public void setDirection(Direction value) { direction = value; }
    public void setSprite(TextureAtlasSprite value) { sprite = value; }
    public void setTintIndex(int value) { tint = value; }
    public void setShade(boolean value) { shade = value; }
    public void setHasAmbientOcclusion(boolean value) { ambient = value; }
    public MeshBuilder4 point(float x, float y, float z) {
        at += STRIDE;
        v[at] = Float.floatToRawIntBits(x);
        v[at+1] = Float.floatToRawIntBits(y);
        v[at+2] = Float.floatToRawIntBits(z);
        return this;
    }
    public MeshBuilder4 setColor(int r, int g, int b, int a) { v[at+COLOR] = r | g << 8 | b << 16 | a << 24; return this; }
    public MeshBuilder4 setUv(float u, float w) {
        v[at+UV0] = Float.floatToRawIntBits(u);
        v[at+UV0+1] = Float.floatToRawIntBits(w);
        return this;
    }
    public MeshBuilder4 setUv2(int block, int sky) { v[at+UV2] = block | sky << 16; return this; }
    public MeshBuilder4 setNormal(float x, float y, float z) { v[at+NORMAL] = packed(x,y,z); return this; }
    static int packed(float x, float y, float z) {
        return (Math.round(x*127) & 255) | (Math.round(y*127) & 255) << 8 | (Math.round(z*127) & 255) << 16;
    }
    public BakedQuad finish() {
        if (at != STRIDE * 3 || sprite == null || direction == null) throw new IllegalStateException("Incomplete mesh face");
        at=-STRIDE;
        return new MeshQuad(v.clone(), tint, direction, sprite, shade, ambient);
    }
}
