package com.l1ght.samidare.client.model;

import com.l1ght.samidare.client.model.SceneQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

public final class MeshQuad extends SceneQuad {
    private final boolean ambient;
    public MeshQuad(int[] data, int tint, Direction direction, TextureAtlasSprite sprite, boolean shade, boolean ambient) {
        super(data, tint, direction, sprite, shade);
        this.ambient = ambient;
    }
    public boolean ambient() { return ambient; }
    public static boolean ambient(SceneQuad quad) { return !(quad instanceof MeshQuad mesh) || mesh.ambient; }
}
