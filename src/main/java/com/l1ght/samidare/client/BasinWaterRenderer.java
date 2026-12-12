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
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

public final class BasinWaterRenderer implements IClientFluidTypeExtensions {
    private static final ResourceLocation STILL = new ResourceLocation("minecraft", "block/water_still");
    private static final ResourceLocation FLOW = new ResourceLocation("minecraft", "block/water_flow");

    @Override
    public ResourceLocation getStillTexture() {
        return STILL;
    }

    @Override
    public ResourceLocation getFlowingTexture() {
        return FLOW;
    }

    public boolean renderFluid(FluidState fluid, BlockAndTintGetter level, BlockPos pos, VertexConsumer consumer, BlockState block) {
        var sprite = net.minecraft.client.Minecraft.getInstance().getTextureAtlas(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS).apply(STILL);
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
        if (basin == BasinWater.Basin.CITY_FOUNTAIN || basin == BasinWater.Basin.CITY_LAB_SINK) {
            var flow = net.minecraft.client.Minecraft.getInstance().getTextureAtlas(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS).apply(FLOW);
            if (flow != null) {
                double[][] path = basin == BasinWater.Basin.CITY_FOUNTAIN ? new double[][]{
                    {6.38,15.09,11.36}, {6.86,15.61,10.52}, {7.36,15.48,9.47}, {7.74,14.76,8.70}, {8,11.45,8.28}
                } : new double[][]{{11.30,17.59,10.77},{11.30,14.64,10.77}};
                for (int i = 0; i < path.length - 1; i++) jet(consumer, flow, pos, turn, path[i], path[i+1], tint, light);
            }
        }
        return true;
    }

    private static void jet(VertexConsumer consumer, TextureAtlasSprite sprite, BlockPos pos, int turn,
            double[] a, double[] b, int tint, int light) {
        for (int side = 0; side < 4; side++) {
            double x0 = side < 2 ? -.15 : side == 2 ? .15 : -.15;
            double x1 = side < 2 ? .15 : x0;
            double z0 = side == 0 ? -.15 : side == 1 ? .15 : -.15;
            double z1 = side < 2 ? z0 : .15;
            flowVertex(consumer,sprite,pos,turn,a,x0,z0,0,0,tint,light);
            flowVertex(consumer,sprite,pos,turn,b,x0,z0,0,.5f,tint,light);
            flowVertex(consumer,sprite,pos,turn,b,x1,z1,.12f,.5f,tint,light);
            flowVertex(consumer,sprite,pos,turn,a,x1,z1,.12f,0,tint,light);
            flowVertex(consumer,sprite,pos,turn,a,x1,z1,.12f,0,tint,light);
            flowVertex(consumer,sprite,pos,turn,b,x1,z1,.12f,.5f,tint,light);
            flowVertex(consumer,sprite,pos,turn,b,x0,z0,0,.5f,tint,light);
            flowVertex(consumer,sprite,pos,turn,a,x0,z0,0,0,tint,light);
        }
    }

    private static void flowVertex(VertexConsumer out, TextureAtlasSprite sprite, BlockPos pos, int turn,
            double[] p, double dx, double dz, float u, float v, int tint, int light) {
        double x = p[0] + dx, z = p[2] + dz;
        for (int i = 0; i < turn; i++) {
            double previous = x;
            x = 16 - z;
            z = previous;
        }
        out.vertex(SectionPos.sectionRelative(pos.getX()) + (float)x/16,
                        SectionPos.sectionRelative(pos.getY()) + (float)p[1]/16,
                        SectionPos.sectionRelative(pos.getZ()) + (float)z/16)
                .color(tint).uv(sprite.getU(16f * u),sprite.getV(16f * v)).uv2(light).normal(0,1,0).endVertex();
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
        float u = sprite.getU(16f * (float) (surface.xOffset()+x) / surface.totalWidth());
        float v = sprite.getV(16f * (float) z / 16);
        consumer.vertex(SectionPos.sectionRelative(pos.getX()) + (float) worldX / 16,
                        SectionPos.sectionRelative(pos.getY()) + (float) surface.y() / 16,
                        SectionPos.sectionRelative(pos.getZ()) + (float) worldZ / 16)
                .color(tint).uv(u, v).uv2(light).normal(0, 1, 0).endVertex();
    }
}
