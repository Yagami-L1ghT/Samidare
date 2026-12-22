package com.l1ght.samidare.client;

import com.l1ght.samidare.block.CrossingBlock;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.model.data.ModelData;

final class CrossingRenderer implements com.l1ght.samidare.client.Renderer261<CrossingBlock.Entity> {
    static final ModelIdentifier ARM = model("rail_crossing_barrier_arm"),
            ARM_ROOT = model("rail_crossing_barrier_arm_root"), ARM_TIP = model("rail_crossing_barrier_arm_tip"),
            LAMP0 = model("rail_crossing_warning_light_lamp0"), LAMP1 = model("rail_crossing_warning_light_lamp1");
    private final RandomSource random = RandomSource.create();

    CrossingRenderer(BlockEntityRendererProvider.Context context) {

    }

    private static ModelIdentifier model(String id) {
        return ModelIdentifier.standalone(Identifier.fromNamespaceAndPath("samidare", "block/structure/" + id));
    }

    @Override
    public void render(CrossingBlock.Entity entity, float tick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var state = entity.getBlockState();
        var level = entity.getLevel();
        long time = level == null ? 60 : level.getGameTime();
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(state.getValue(CrossingBlock.FACING))));
        pose.translate(-.5, 0, -.5);
        if (((CrossingBlock) state.getBlock()).barrier) {
            double height = 9.75 / 16;
            pose.translate(.75, height, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(84 * (1 - entity.armDown(time, tick))));
            pose.translate(0, -height, 0);
            var arm = get(ARM);
            for (int i = 0; i < CrossingBlock.ARM_BLOCKS; i++) {
                draw(i == 0 ? get(ARM_ROOT) : i == CrossingBlock.ARM_BLOCKS - 1 ? get(ARM_TIP) : arm,
                        state, pose, buffers, light, overlay);
                pose.translate(1, 0, 0);
            }
        } else if (state.getValue(BlockStateProperties.POWERED)) {
            draw(get(time / 10 % 2 == 0 ? LAMP0 : LAMP1), state, pose, buffers, LightCoordsUtil.FULL_BRIGHT, overlay);
        }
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
    public AABB getRenderBoundingBox(CrossingBlock.Entity entity) {
        return new AABB(entity.getBlockPos()).inflate(CrossingBlock.ARM_BLOCKS + 1);
    }
}
