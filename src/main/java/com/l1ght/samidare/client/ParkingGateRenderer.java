package com.l1ght.samidare.client;

import com.l1ght.samidare.block.ParkingGateBlock;
import com.l1ght.samidare.block.Shape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.model.data.ModelData;

final class ParkingGateRenderer implements BlockEntityRenderer<ParkingGateBlock.Entity> {
    static final ModelResourceLocation ARM = armModel(""), ARM_ROOT = armModel("_root"), ARM_TIP = armModel("_tip");

    private static ModelResourceLocation armModel(String suffix) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath("samidare", "block/road/parking_barrier_gate_arm" + suffix));
    }
    private final net.minecraft.client.renderer.block.BlockRenderDispatcher blocks;
    private final RandomSource random = RandomSource.create();

    ParkingGateRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(ParkingGateBlock.Entity entity, float tick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = entity.getBlockState();
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(state.getValue(ParkingGateBlock.FACING))));
        pose.translate(-.5, 0, -.5);
        float raised = ParkingGateBlock.raised(state.getValue(ParkingGateBlock.OPEN), entity.changed,
                entity.getLevel().getGameTime(), tick);
        pose.translate(.75, 11 / 16f, .5);
        pose.mulPose(Axis.ZP.rotationDegrees(80 * raised));
        pose.translate(-.75, -11 / 16f, -.5);
        var models = Minecraft.getInstance().getModelManager();
        pose.translate(.75, 0, 0);
        random.setSeed(42);
        for (int i = 0; i < 3; i++) {
            var arm = models.getModel(i == 0 ? ARM_ROOT : i == 2 ? ARM_TIP : ARM);
            for (var layer : arm.getRenderTypes(state, random, ModelData.EMPTY)) {
                var consumers = buffers.getBuffer(RenderTypeHelper.getEntityRenderType(layer, false));
                blocks.getModelRenderer().renderModel(pose.last(), consumers, state, arm, 1, 1, 1, light, overlay, ModelData.EMPTY, layer);
            }
            pose.translate(1, 0, 0);
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(ParkingGateBlock.Entity entity) {
        return new AABB(entity.getBlockPos()).inflate(4);
    }
}
