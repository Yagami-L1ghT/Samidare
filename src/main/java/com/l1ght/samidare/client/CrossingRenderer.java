package com.l1ght.samidare.client;

import com.l1ght.samidare.block.CrossingBlock;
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

final class CrossingRenderer implements BlockEntityRenderer<CrossingBlock.Entity> {
    static final ModelResourceLocation ARM = model("rail_crossing_barrier_arm"),
            ARM_ROOT = model("rail_crossing_barrier_arm_root"), ARM_TIP = model("rail_crossing_barrier_arm_tip"),
            LAMP0 = model("rail_crossing_warning_light_lamp0"), LAMP1 = model("rail_crossing_warning_light_lamp1");
    private final net.minecraft.client.renderer.block.BlockRenderDispatcher blocks;
    private final RandomSource random = RandomSource.create();

    CrossingRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    private static ModelResourceLocation model(String id) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("samidare", "block/structure/" + id));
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
            draw(get(time / 10 % 2 == 0 ? LAMP0 : LAMP1), state, pose, buffers, LightTexture.FULL_BRIGHT, overlay);
        }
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
    public AABB getRenderBoundingBox(CrossingBlock.Entity entity) {
        return new AABB(entity.getBlockPos()).inflate(CrossingBlock.ARM_BLOCKS + 1);
    }
}
