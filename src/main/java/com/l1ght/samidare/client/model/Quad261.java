package com.l1ght.samidare.client.model;

import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import org.joml.Vector3f;

/** Local scratch layout for the 0.1.8 mesh algorithms. Never mutate the input quad or its position vectors. */
public final class Quad261 {
    private Quad261() {}
    public static final int STRIDE = 8, POSITION = 0, COLOR = 3, UV0 = 4, UV2 = 6, NORMAL = 7;

    public static int[] unpack(BakedQuad quad) {
        int[] v = new int[4 * STRIDE];
        for (int i = 0; i < 4; ++i) {
            int j = i * STRIDE;
            var p = quad.position(i);
            v[j] = Float.floatToRawIntBits(p.x());
            v[j+1] = Float.floatToRawIntBits(p.y());
            v[j+2] = Float.floatToRawIntBits(p.z());
            v[j+COLOR] = quad.bakedColors().color(i);
            v[j+UV0] = Float.floatToRawIntBits(UVPair.unpackU(quad.packedUV(i)));
            v[j+UV0+1] = Float.floatToRawIntBits(UVPair.unpackV(quad.packedUV(i)));
            v[j+UV2] = quad.materialInfo().lightEmission() * 0x100010;
            v[j+NORMAL] = quad.bakedNormals().normal(i);
        }
        return v;
    }

    private static Vector3f position(int[] v, int i) {
        int j = i * STRIDE;
        return new Vector3f(Float.intBitsToFloat(v[j]), Float.intBitsToFloat(v[j+1]), Float.intBitsToFloat(v[j+2]));
    }

    private static long uv(int[] v, int i) {
        int j = i * STRIDE + UV0;
        return UVPair.pack(Float.intBitsToFloat(v[j]), Float.intBitsToFloat(v[j+1]));
    }

    /** Preserve the originating chunk and item passes, AO and custom per-vertex normals/colours. */
    public static BakedQuad bake(BakedQuad source, int[] v, int tint, Direction face, TextureAtlasSprite sprite, boolean shade, boolean ao) {
        if (v.length != STRIDE * 4) throw new IllegalArgumentException("Expected exactly four vertices");
        var m = source.materialInfo();
        var info = new BakedQuad.MaterialInfo(sprite, m.layer(), m.itemRenderType(), tint, shade, m.lightEmission(), ao);
        return new BakedQuad(position(v,0), position(v,1), position(v,2), position(v,3),
                uv(v,0), uv(v,1), uv(v,2), uv(v,3), face, info,
                BakedNormals.of(v[NORMAL], v[STRIDE+NORMAL], v[2*STRIDE+NORMAL], v[3*STRIDE+NORMAL]),
                BakedColors.of(v[COLOR], v[STRIDE+COLOR], v[2*STRIDE+COLOR], v[3*STRIDE+COLOR]));
    }
}
