package com.l1ght.samidare.client.model;

import java.util.List;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** Shared input to terrain extraction, inventory rendering and terminal preview. */
public interface SceneModel {
    List<SceneQuad> getQuads(BlockState state, Direction side, RandomSource random);
    TextureAtlasSprite getParticleIcon();
    boolean useAmbientOcclusion();
    boolean isGui3d();
    boolean usesBlockLight();
    boolean isCustomRenderer();
    ItemTransforms getTransforms();
    ItemOverrides getOverrides();
}
