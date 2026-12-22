package com.l1ght.samidare.client;

import com.l1ght.samidare.home.RollerCargo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.BlockItem;

final class RollerCargoRenderer extends EntityRenderer<RollerCargo, RollerCargoRenderer.State> {
    static final class State extends net.minecraft.client.renderer.entity.state.EntityRenderState {
        final net.minecraft.client.renderer.item.ItemStackRenderState item = new net.minecraft.client.renderer.item.ItemStackRenderState();
        boolean block;
    }
    private final net.minecraft.client.renderer.item.ItemModelResolver items;
    RollerCargoRenderer(EntityRendererProvider.Context ctx) { super(ctx); items = ctx.getItemModelResolver(); }
    @Override public State createRenderState(){return new State();}
    @Override public void extractRenderState(RollerCargo e,State state,float partial){
        super.extractRenderState(e,state,partial);
        var stack=e.loadStack(); state.block=stack.getItem() instanceof BlockItem;
        items.updateForNonLiving(state.item,stack,ItemDisplayContext.GROUND,e);
    }
    @Override public void submit(State state,PoseStack pose,net.minecraft.client.renderer.SubmitNodeCollector out,
                                 net.minecraft.client.renderer.state.level.CameraRenderState camera){
        if(!state.item.isEmpty()){
            pose.pushPose();
            pose.translate(0,state.block?.135:.045,0);
            if(!state.block)pose.mulPose(Axis.XP.rotationDegrees(90));
            state.item.submit(pose,out,state.lightCoords,OverlayTexture.NO_OVERLAY,state.outlineColor);
            pose.popPose();
        }
        super.submit(state,pose,out,camera);
    }
}
