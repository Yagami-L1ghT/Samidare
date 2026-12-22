package com.l1ght.samidare.client;

import com.l1ght.samidare.block.RoadSignalBlock;
import com.l1ght.samidare.block.Shape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import com.l1ght.samidare.client.model.SceneModel;
import com.l1ght.samidare.client.model.ModelIdentifier;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.model.data.ModelData;

import java.util.List;

final class RoadSignalRenderer implements com.l1ght.samidare.client.Renderer261<RoadSignalBlock.Entity> {
    static final List<ModelIdentifier> MODELS = List.of(
            model("road_signal_vehicle"), model("road_signal_vehicle_green"), model("road_signal_vehicle_yellow"), model("road_signal_vehicle_red"),
            model("road_signal_pedestrian"), model("road_signal_pedestrian_green"), model("road_signal_pedestrian_red"),
            model("road_signal_pole"), model("road_signal_arm"), model("road_signal_controller"), model("road_signal_button"));
    private static final ModelIdentifier VEHICLE_GREEN = model("road_signal_vehicle_green"),
            VEHICLE_YELLOW = model("road_signal_vehicle_yellow"), VEHICLE_RED = model("road_signal_vehicle_red"),
            PED_GREEN = model("road_signal_pedestrian_green"), PED_RED = model("road_signal_pedestrian_red");
    private final RandomSource random = RandomSource.create();

    RoadSignalRenderer(BlockEntityRendererProvider.Context context) {

    }

    private static ModelIdentifier model(String id) {
        return ModelIdentifier.standalone(Identifier.fromNamespaceAndPath("samidare", "block/road/" + id));
    }

    @Override
    public void render(RoadSignalBlock.Entity entity, float tick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var state = entity.getBlockState();
        long time = entity.getLevel().getGameTime();
        var block = (RoadSignalBlock) state.getBlock();
        int lamp = block.currentLamp(state, time);
        if (lamp < 0) return;
        ModelIdentifier location = block.pedestrian ? (lamp == 0 ? PED_GREEN : PED_RED)
                : (lamp == 0 ? VEHICLE_GREEN : lamp == 1 ? VEHICLE_YELLOW : VEHICLE_RED);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(state.getValue(RoadSignalBlock.FACING))));
        pose.translate(-.5, 0, -.5);
        draw(get(location), state, pose, buffers, LightCoordsUtil.FULL_BRIGHT, overlay);
        pose.popPose();
    }

    private static SceneModel get(ModelIdentifier location) {
        return com.l1ght.samidare.client.model.SceneBake261.get(location);
    }

    private void draw(SceneModel model, BlockState state, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        random.setSeed(42);
        for (var layer : model.getRenderTypes(state, random, ModelData.EMPTY)) {
            var consumers = buffers.getBuffer(com.l1ght.samidare.client.model.Mesh261.entity(layer, false));
            com.l1ght.samidare.client.model.Mesh261.render(pose.last(), consumers, state, model, 1, 1, 1, light, overlay, ModelData.EMPTY, layer);
        }
    }

    @Override
    public AABB getRenderBoundingBox(RoadSignalBlock.Entity entity) {
        return new AABB(entity.getBlockPos());
    }
}
