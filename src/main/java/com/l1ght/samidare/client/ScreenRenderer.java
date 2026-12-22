package com.l1ght.samidare.client;

import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.screen.BillboardBlock;
import com.l1ght.samidare.screen.ScreenBlock;
import com.l1ght.samidare.screen.ScreenBlockEntity;
import com.l1ght.samidare.screen.ScreenClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;

public final class ScreenRenderer implements com.l1ght.samidare.client.Renderer261<ScreenBlockEntity> {
    public ScreenRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(ScreenBlockEntity screen, float tick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (screen.image.isEmpty() || screen.w <= 0 || screen.h <= 0) return;
        var state = screen.getBlockState();
        var board = state.getBlock() instanceof BillboardBlock b ? b.plane : null;
        float x0 = 0, y0 = 0, x1 = 1, y1 = 1, z = 13.6f;
        var key = new ScreenClient.Key(screen.image, screen.precision, screen.fit, screen.w, screen.h);
        if (board != null) {
            x0 = (float) (16 - board.x1()) / 16;
            x1 = (float) (16 - board.x0()) / 16;
            y0 = (float) (16 - board.y1()) / 16;
            y1 = (float) (16 - board.y0()) / 16;
            z = (float) board.z();
            key = new ScreenClient.Key(screen.image, Math.max(1, screen.precision / 4), screen.fit,
                    Math.max(1, Math.round((x1 - x0) * 4)), Math.max(1, Math.round((y1 - y0) * 4)));
        }
        var texture = ScreenClient.texture(key);
        if (texture == null) return;
        int lit = state.hasProperty(ScreenBlock.LIT) && state.getValue(ScreenBlock.LIT) ? LightCoordsUtil.FULL_BRIGHT : light;
        float u0 = board != null ? 0 : (float) screen.u / screen.w, u1 = board != null ? 1 : (float) (screen.u + 1) / screen.w;
        float v0 = board != null ? 0 : (float) screen.v / screen.h, v1 = board != null ? 1 : (float) (screen.v + 1) / screen.h;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING))));
        pose.translate(.5, 1, (z - .05) / 16 - .5);
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        var out = buffers.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(texture));
        var last = pose.last();
        vertex(out, last, x0, y0, u0, v0, lit);
        vertex(out, last, x0, y1, u0, v1, lit);
        vertex(out, last, x1, y1, u1, v1, lit);
        vertex(out, last, x1, y0, u1, v0, lit);
        pose.popPose();
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float u, float v, int light) {
        out.addVertex(pose, x, y, 0).setColor(255, 255, 255, 255).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, -1);
    }

    @Override
    public AABB getRenderBoundingBox(ScreenBlockEntity screen) {
        var box = new AABB(screen.getBlockPos());
        return screen.getBlockState().getBlock() instanceof BillboardBlock ? box.inflate(4) : box;
    }
}
