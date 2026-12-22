package com.l1ght.samidare.client;

import com.l1ght.samidare.client.model.*;
import com.l1ght.samidare.block.ParkingGateBlock;
import com.l1ght.samidare.block.Shape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import com.l1ght.samidare.client.model.SceneModel;
import com.l1ght.samidare.client.model.ModelIdentifier;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

final class ParkingGateRenderer implements com.l1ght.samidare.client.Renderer261<ParkingGateBlock.Entity> {
    static final ModelIdentifier ARM = armModel(""), ARM_ROOT = armModel("_root"), ARM_TIP = armModel("_tip");

    private static ModelIdentifier armModel(String suffix) {
        return ModelEvent.standalone(
                Identifier.fromNamespaceAndPath("samidare", "block/road/parking_barrier_gate_arm" + suffix));
    }
    private final RandomSource random = RandomSource.create();

    ParkingGateRenderer(BlockEntityRendererProvider.Context context) {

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
            var arm = com.l1ght.samidare.client.model.SceneBake261.get(i == 0 ? ARM_ROOT : i == 2 ? ARM_TIP : ARM);
            for (var layer : LayeredModel.layers(arm, state, random, ModelData.EMPTY)) {
                var consumers = buffers.getBuffer(RenderTypeHelper.getEntityRenderType(layer, false));
                com.l1ght.samidare.client.model.Mesh261.render(pose.last(), consumers, state, LayeredModel.pass(arm, ModelData.EMPTY, layer), 1, 1, 1, light, overlay);
            }
            pose.translate(1, 0, 0);
        }
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen() { return true; }
}
