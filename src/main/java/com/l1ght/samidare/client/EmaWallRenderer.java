package com.l1ght.samidare.client;

import com.l1ght.samidare.client.sra.DynamicRenderPolicy;
import com.l1ght.samidare.client.sra.DynamicRenderPolicy.Part;
import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.shrine.EmaWallBlock;
import com.l1ght.samidare.shrine.EmaWallBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

final class EmaWallRenderer implements BlockEntityRenderer<EmaWallBlockEntity> {
    private static final ModelResourceLocation[] PLAQUES = {
            plaque("maple"), plaque("cedar"), plaque("seal")
    };
    private final BlockRenderDispatcher blocks;

    EmaWallRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    private static ModelResourceLocation plaque(String tone) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
                Samidare.MOD_ID, "block/shrine/ema_hanging_" + tone));
    }

    static void registerModels(ModelEvent.RegisterAdditional event) {
        for (var model : PLAQUES) event.register(model);
    }

    @Override
    public void render(EmaWallBlockEntity wall, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        int occupied = wall.occupied();
        var level = wall.getLevel();
        if (occupied == 0) return;
        var state = wall.getBlockState();
        var facing = state.getValue(EmaWallBlock.FACING);
        var manager = Minecraft.getInstance().getModelManager();
        var consumer = buffers.getBuffer(RenderTypeHelper.getEntityRenderType(RenderType.solid(), false));
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(facing)));
        pose.translate(-2.5, 0, -.5);
        boolean localLighting = level != null && DynamicRenderPolicy.draw(wall, Part.INDIVIDUAL_LIGHT);
        var front = wall.getBlockPos().relative(facing);
        int seed = wall.getBlockPos().hashCode();
        for (int slots = occupied; slots != 0; slots &= slots - 1) {
            int slot = Integer.numberOfTrailingZeros(slots);
            double x = EmaWallBlock.slotX(slot);
            double y = EmaWallBlock.slotY(slot);
            int variant = Math.floorMod(seed + slot * 7 + slot / 6, PLAQUES.length);
            float roll = Math.floorMod(seed + slot * 11, 9) - 4;
            int localLight = !localLighting ? light : LevelRenderer.getLightColor(level,
                    front.relative(facing.getCounterClockWise(), 2 - (int) x / 16).above((int) y / 16));
            pose.pushPose();
            pose.translate(x / 16, (y + EmaWallBlock.CORD_Y) / 16, EmaWallBlock.PLAQUE_BACK / 16);
            pose.mulPose(Axis.ZP.rotationDegrees(roll));
            pose.translate(-.5, -.5 - EmaWallBlock.CORD_Y / 16, -.5);
            blocks.getModelRenderer().renderModel(pose.last(), consumer, state, manager.getModel(PLAQUES[variant]),
                    1, 1, 1, localLight, overlay, ModelData.EMPTY, RenderType.solid());
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(EmaWallBlockEntity wall) {
        var pos = wall.getBlockPos();
        var facing = wall.getBlockState().getValue(EmaWallBlock.FACING);
        return new AABB(pos).minmax(new AABB(pos.relative(facing.getCounterClockWise(), 2).above(2)));
    }
}
