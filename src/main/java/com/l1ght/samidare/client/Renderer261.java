package com.l1ght.samidare.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/** Keep the original draw routines on the extraction side of 26.1's render boundary. */
public interface Renderer261<T extends BlockEntity> extends BlockEntityRenderer<T, Renderer261.State> {
    final class State extends BlockEntityRenderState { private Draw261 mesh; }
    void render(T entity,float partial,PoseStack local,MultiBufferSource buffers,int light,int overlay);
    @Override default State createRenderState(){ return new State(); }
    @Override default void extractRenderState(T entity,State state,float partial,Vec3 camera,ModelFeatureRenderer.CrumblingOverlay cracks){
        BlockEntityRenderer.super.extractRenderState(entity,state,partial,camera,cracks);
        var data=new Draw261();
        render(entity,partial,new PoseStack(),data,state.lightCoords,OverlayTexture.NO_OVERLAY);
        state.mesh=data;
    }
    @Override default void submit(State state,PoseStack pose,SubmitNodeCollector collector,CameraRenderState camera){
        state.mesh.submit(pose,collector);
    }
}
