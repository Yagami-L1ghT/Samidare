package com.l1ght.samidare.client;

import com.l1ght.samidare.block.RoadSignalBlock;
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
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.List;

final class RoadSignalRenderer implements BlockEntityRenderer<RoadSignalBlock.Entity> {
    static final List<ModelResourceLocation> MODELS = List.of(
            model("road_signal_vehicle"), model("road_signal_vehicle_green"), model("road_signal_vehicle_yellow"), model("road_signal_vehicle_red"),
            model("road_signal_pedestrian"), model("road_signal_pedestrian_green"), model("road_signal_pedestrian_red"),
            model("road_signal_pole"), model("road_signal_arm"), model("road_signal_controller"), model("road_signal_button"));
    private static final ModelResourceLocation VEHICLE_GREEN = model("road_signal_vehicle_green"),
            VEHICLE_YELLOW = model("road_signal_vehicle_yellow"), VEHICLE_RED = model("road_signal_vehicle_red"),
            PED_GREEN = model("road_signal_pedestrian_green"), PED_RED = model("road_signal_pedestrian_red");
    private final net.minecraft.client.renderer.block.BlockRenderDispatcher blocks;
    private final RandomSource random = RandomSource.create();

    RoadSignalRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    private static ModelResourceLocation model(String id) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("samidare", "block/road/" + id));
    }

    @Override
    public void render(RoadSignalBlock.Entity entity, float tick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var state = entity.getBlockState();
        long time = entity.getLevel().getGameTime();
        var block = (RoadSignalBlock) state.getBlock();
        int lamp = RoadSignalBlock.lamp(time, state.getValue(RoadSignalBlock.FACING), block.pedestrian);
        if (lamp < 0) return;
        ModelResourceLocation location = block.pedestrian ? (lamp == 0 ? PED_GREEN : PED_RED)
                : (lamp == 0 ? VEHICLE_GREEN : lamp == 1 ? VEHICLE_YELLOW : VEHICLE_RED);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(state.getValue(RoadSignalBlock.FACING))));
        pose.translate(-.5, 0, -.5);
        draw(get(location), state, pose, buffers, LightTexture.FULL_BRIGHT, overlay);
        pose.popPose();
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
    public AABB getRenderBoundingBox(RoadSignalBlock.Entity entity) {
        return new AABB(entity.getBlockPos());
    }
}
