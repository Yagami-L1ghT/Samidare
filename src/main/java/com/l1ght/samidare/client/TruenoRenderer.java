package com.l1ght.samidare.client;

import com.l1ght.samidare.block.Trueno;
import com.l1ght.samidare.block.Shape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.model.data.ModelData;

final class TruenoRenderer implements BlockEntityRenderer<Trueno.Hinges> {
    private static final ModelResourceLocation[] PARTS = new ModelResourceLocation[5];
    private static final float[][] PIVOTS = {{3, 0, 28}, {29, 0, 28}, {0, 14.25f, 27}, {0, 16.41f, 66}, {0, 12.52f, 13}};
    private static final float[] ANGLES = {-59, 59, 49, -61, 31};
    static void register(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) {
        for (int i = 0; i < PARTS.length; i++) {
            PARTS[i] = ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("samidare", "block/road/ae86_part_" + i));
            event.register(PARTS[i]);
        }
    }
    private final net.minecraft.client.renderer.block.BlockRenderDispatcher blocks;
    private final RandomSource random = RandomSource.create();

    TruenoRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    @Override public void render(Trueno.Hinges entity, float tick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var state = entity.getBlockState();
        if (entity.getLevel() == null || !(state.getBlock() instanceof Trueno)) return;
        long now = entity.getLevel().getGameTime();
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(state.getValue(Trueno.FACING))));
        pose.translate(-.5, 0, -.5);
        for (int i = 0; i < PARTS.length; i++) {
            float amount = entity.progress(i, now, tick);
            pose.pushPose();
            if (amount > 0) {
                var p = PIVOTS[i];
                pose.translate(p[0]/16, p[1]/16, p[2]/16);
                pose.mulPose((i < 2 ? Axis.YP : Axis.XP).rotationDegrees(ANGLES[i] * amount));
                pose.translate(-p[0]/16, -p[1]/16, -p[2]/16);
            }
            draw(get(PARTS[i]), state, pose, buffers, i == 4 && amount > .6f ? LightTexture.FULL_BRIGHT : light, overlay);
            if (i == 1) lettering(pose, buffers, light, overlay);
            pose.popPose();
        }
        pose.popPose();
    }

    // Separate ink like the shop fascia: no backing quad, no extra terrain sprite.
    private static final net.minecraft.client.renderer.RenderType INK = net.minecraft.client.renderer.RenderType.entityCutout(
            ResourceLocation.fromNamespaceAndPath("samidare", "textures/sign/ae86.png"));
    private static void lettering(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var out = buffers.getBuffer(INK);
        for (int i = 0; i < 4; i++) {
            int u = i / 2, v = i == 1 || i == 2 ? 1 : 0;
            out.addVertex(pose.last(), 29.56f / 16, (12.43f - 2.125f * v) / 16, (46 - 17 * u) / 16f)
                    .setColor(-1).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose.last(), 1, 0, 0);
        }
    }

    private static BakedModel get(ModelResourceLocation location) {
        return Minecraft.getInstance().getModelManager().getModel(location);
    }

    private void draw(BakedModel model, BlockState state, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        random.setSeed(42);
        for (var layer : model.getRenderTypes(state, random, ModelData.EMPTY)) {
            var consumers = buffers.getBuffer(RenderTypeHelper.getEntityRenderType(layer, false));
            blocks.getModelRenderer().renderModel(pose.last(), consumers, state, model, 1, 1, 1, light, overlay, ModelData.EMPTY, layer);
        }
    }

    @Override
    public AABB getRenderBoundingBox(Trueno.Hinges entity) {
        return new AABB(entity.getBlockPos()).inflate(5, 2, 5);
    }
}
