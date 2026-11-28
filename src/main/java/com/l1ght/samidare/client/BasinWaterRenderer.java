package com.l1ght.samidare.client;

import com.l1ght.samidare.block.BasinWater;
import com.l1ght.samidare.block.Shape;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.textures.FluidSpriteCache;

final class BasinWaterRenderer implements IClientFluidTypeExtensions {
    private static final ResourceLocation STILL = ResourceLocation.withDefaultNamespace("block/water_still");
    private static final ResourceLocation FLOW = ResourceLocation.withDefaultNamespace("block/water_flow");

    @Override
    public ResourceLocation getStillTexture() {
        return STILL;
    }

    @Override
    public ResourceLocation getFlowingTexture() {
        return FLOW;
    }

    @Override
    public boolean renderFluid(FluidState fluid, BlockAndTintGetter level, BlockPos pos, VertexConsumer consumer, BlockState block) {
        var sprite = FluidSpriteCache.getSprite(STILL);
        if (sprite == null) return true;
        var vanilla = Fluids.WATER.defaultFluidState();
        int tint = IClientFluidTypeExtensions.of(vanilla).getTintColor(vanilla, level, pos) | 0xFF000000;
        int here = LevelRenderer.getLightColor(level, pos);
        int above = LevelRenderer.getLightColor(level, pos.above());
        int light = Math.max(here & 0xFF, above & 0xFF) | Math.max(here >>> 16, above >>> 16) << 16;
        int turn = Shape.rotY(BasinWater.facing(fluid)) / 90;
        var basin = BasinWater.basin(fluid);
        for (BasinWater.Surface surface : basin.surfaces()) {
            vertex(consumer, sprite, pos, turn, surface, surface.x0(), surface.z0(), tint, light);
            vertex(consumer, sprite, pos, turn, surface, surface.x0(), surface.z1(), tint, light);
            vertex(consumer, sprite, pos, turn, surface, surface.x1(), surface.z1(), tint, light);
            vertex(consumer, sprite, pos, turn, surface, surface.x1(), surface.z0(), tint, light);
        }
        return true;
    }

    private static void vertex(VertexConsumer consumer, TextureAtlasSprite sprite, BlockPos pos, int turn,
            BasinWater.Surface surface, double x, double z, int tint, int light) {
        double worldX = x;
        double worldZ = z;
        switch (turn) {
            case 1 -> {
                worldX = 16-z;
                worldZ = x;
            }
            case 2 -> {
                worldX = 16-x;
                worldZ = 16-z;
            }
            case 3 -> {
                worldX = z;
                worldZ = 16-x;
            }
        }
        float u = sprite.getU((float) (surface.xOffset()+x) / surface.totalWidth());
        float v = sprite.getV((float) z / 16);
        consumer.addVertex(SectionPos.sectionRelative(pos.getX()) + (float) worldX / 16,
                        SectionPos.sectionRelative(pos.getY()) + (float) surface.y() / 16,
                        SectionPos.sectionRelative(pos.getZ()) + (float) worldZ / 16)
                .setColor(tint).setUv(u, v).setLight(light).setNormal(0, 1, 0);
    }
}
