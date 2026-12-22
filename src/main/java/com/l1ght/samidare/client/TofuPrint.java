package com.l1ght.samidare.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** One print per run, folded over the curved hood. Narrow fronts have their own lettering, never squeezed UVs. */
final class TofuPrint {
    private static final RenderType INK = net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(
            Identifier.fromNamespaceAndPath("samidare", "textures/sign/fujiwara.png"));

    static void draw(PoseStack.Pose pose, MultiBufferSource buffers, int panels, int light) {
        int width = Math.min(3, panels);
        float left = (panels - width) / 2;
        float u = width * .25f, v = (width - 1) * .25f;
        var out = buffers.getBuffer(INK);
        // Match the static lamp profile in model units. The area above 14.25 is blank.
        band(out, pose, light, left, width, u, v, 14.25f, 9.75f, 12.75f, 8.24f);
        band(out, pose, light, left, width, u, v, 12.75f, 8.24f, 11, 7.32f);
        band(out, pose, light, left, width, u, v, 11, 7.32f, 9, 7);
        band(out, pose, light, left, width, u, v, 9, 7, .5f, 7);
    }

    private static void band(VertexConsumer out, PoseStack.Pose pose, int light, float left, float width,
                             float u, float v, float top, float zTop, float bottom, float zBottom) {
        float y0 = 1 - top / 16, y1 = 1 - bottom / 16;
        float z0 = (zTop - 7) / 16, z1 = (zBottom - 7) / 16;
        vertex(out, pose, light, left, y0, 0, v + y0 / 4, z0);
        vertex(out, pose, light, left, y1, 0, v + y1 / 4, z1);
        vertex(out, pose, light, left + width, y1, u, v + y1 / 4, z1);
        vertex(out, pose, light, left + width, y0, u, v + y0 / 4, z0);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, int light, float x, float y, float u, float v, float z) {
        out.addVertex(pose, x, y, z).setColor(255, 255, 255, 255).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, -1);
    }
}
