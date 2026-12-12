package com.l1ght.samidare.client.model;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

public final class MeshQuad extends BakedQuad {
    private final boolean ambient;
    public MeshQuad(int[] data, int tint, Direction direction, TextureAtlasSprite sprite, boolean shade, boolean ambient) {
        super(data, tint, direction, sprite, shade);
        this.ambient = ambient;
    }
    public boolean ambient() { return ambient; }
    public static boolean ambient(BakedQuad quad) { return !(quad instanceof MeshQuad mesh) || mesh.ambient; }
}
