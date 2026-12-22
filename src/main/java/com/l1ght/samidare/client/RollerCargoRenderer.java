package com.l1ght.samidare.client;

import com.l1ght.samidare.home.RollerCargo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.BlockItem;

final class RollerCargoRenderer extends EntityRenderer<RollerCargo> {
    private final ItemRenderer items;
    RollerCargoRenderer(EntityRendererProvider.Context ctx) { super(ctx); items = ctx.getItemRenderer(); }
    @Override public ResourceLocation getTextureLocation(RollerCargo e) { return TextureAtlas.LOCATION_BLOCKS; }
    @Override public void render(RollerCargo e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var stack = e.loadStack();
        if (stack.isEmpty()) return;
        boolean block = stack.getItem() instanceof BlockItem;
        pose.pushPose();
        pose.translate(0,block ? .135 : .045,0);
        if (!block) pose.mulPose(Axis.XP.rotationDegrees(90));
        items.renderStatic(stack, ItemDisplayContext.GROUND,light,OverlayTexture.NO_OVERLAY,pose,buffers,e.level(),e.getId());
        pose.popPose();
    }
}
