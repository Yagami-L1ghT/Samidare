package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.block.konbini.AutoDoorBlock;
import com.l1ght.samidare.block.konbini.AutoDoorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.model.data.ModelData;

final class AutoDoorRenderer implements BlockEntityRenderer<AutoDoorBlockEntity> {
    static final ModelResourceLocation[][] LEAVES = new ModelResourceLocation[AutoDoorBlock.Pair.values().length][2];
    static {
        for (var pair : AutoDoorBlock.Pair.values()) {
            for (int row = 0; row < 2; row++) LEAVES[pair.ordinal()][row] = leaf(pair, row);
        }
    }
    private final BlockRenderDispatcher blocks;
    private final RandomSource random = RandomSource.create();

    AutoDoorRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(AutoDoorBlockEntity door, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int packedLight, int overlay) {
        var state = door.getBlockState();
        if (!state.getValue(AutoDoorBlock.MOVING)) return;
        var level = door.getLevel();
        float distance = door.progress(level.getGameTime(), partialTick) * AutoDoorBlock.slideDirection(state);
        var models = Minecraft.getInstance().getModelManager();
        int angle = Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING));

        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-angle));
        pose.translate(distance - .5, 0, -.5);
        for (int row = 0; row < 2; row++) {
            var model = models.getModel(LEAVES[state.getValue(AutoDoorBlock.PAIR).ordinal()][row]);
            if (model == models.getMissingModel()) {
                pose.translate(0, 1, 0);
                continue;
            }
            int light = LevelRenderer.getLightColor(level, door.getBlockPos().above(row));
            random.setSeed(42);
            for (var layer : model.getRenderTypes(state, random, ModelData.EMPTY)) {
                var consumer = buffers.getBuffer(RenderTypeHelper.getEntityRenderType(layer, false));
                blocks.getModelRenderer().renderModel(pose.last(), consumer, state, model,
                        1, 1, 1, light, overlay, ModelData.EMPTY, layer);
            }
            pose.translate(0, 1, 0);
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(AutoDoorBlockEntity door) {
        var pos = door.getBlockPos();
        return new AABB(pos).inflate(1, 0, 1).expandTowards(0, 1, 0);
    }

    private static ModelResourceLocation leaf(AutoDoorBlock.Pair pair, int row) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID,
                "block/konbini/konbini_auto_door" + pair.suffix() + "_leaf_cell_0_" + row));
    }
}
