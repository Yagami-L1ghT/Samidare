package com.l1ght.samidare.client;

import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.board.DirectionBoardBlock;
import com.l1ght.samidare.board.DirectionBoardBlock.Arrow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

final class DirectionBoardRenderer implements com.l1ght.samidare.client.Renderer261<DirectionBoardBlock.Entity> {
    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath("samidare", "textures/gui/direction_board_arrows.png");
    private static final RenderType ARROWS = net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(ATLAS);
    private static final float EDGE = .20f;
    private static final int IVORY = 0xFFF1EAD5;
    private final Font font;

    DirectionBoardRenderer(BlockEntityRendererProvider.Context context) {
        font = context.font();
    }

    @Override
    public void render(DirectionBoardBlock.Entity sign, float tick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var state = sign.getBlockState();
        if (!(state.getBlock() instanceof DirectionBoardBlock block)) return;
        var text = sign.text();
        if (text.primary().isBlank() && text.secondary().isBlank() && text.english().isBlank() && text.arrow() == Arrow.NONE) return;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(state.getValue(DirectionBoardBlock.FACING))));
        pose.translate(.5, block.h, (DirectionBoardBlock.FACE_DEPTH - .025) / 16 - .5);
        pose.mulPose(Axis.ZP.rotationDegrees(180));

        float size = drawText(font, text, block.w, block.h, pose, buffers, light);
        if (text.arrow() != Arrow.NONE) {
            drawArrow(text.arrow(), block.w - EDGE - size / 2, block.h * .5f, size, pose.last(), buffers.getBuffer(ARROWS), light, overlay);
        }
        pose.popPose();
    }

    static void drawPreview(Font font, DirectionBoardBlock.Text text, int w, int h, GuiGraphicsExtractor g) {
        var preview = new Draw261();
        float size = drawText(font, text, w, h, new PoseStack(), preview, LightCoordsUtil.FULL_BRIGHT);
        preview.extractGui(g);
        if (text.arrow() == Arrow.NONE) return;
        // Blit the same 16x16 sprite without the item shader darkening its ivory pixels.
        int index = text.arrow().ordinal() - 1;
        g.pose().pushMatrix();
        g.pose().translate(w - EDGE - size, (h - size) / 2);
        g.pose().scale(size / 16, size / 16);
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, ATLAS, 0, 0, index % 4 * 16, index / 4 * 16, 16, 16, 64, 32);
        g.pose().popMatrix();
    }

    private static float drawText(Font font, DirectionBoardBlock.Text text, int w, int h, PoseStack pose,
                                  MultiBufferSource buffers, int light) {
        float arrowSize = Math.min(h * .62f, w * .35f);
        float room = (text.arrow() == Arrow.NONE ? w - .23f : w - arrowSize - 2 * EDGE) - .23f;
        boolean english = !text.english().isBlank(), second = !text.primary().isBlank() && !text.secondary().isBlank();
        String primary = text.primary().isBlank() ? text.secondary() : text.primary();
        if (second) primary += "\n" + text.secondary();
        boolean pair = !primary.isBlank() && english;
        float titleHeight = h * (pair ? (second ? .48f : .43f) : (second ? .60f : .57f));
        float subtitleHeight = h * (pair ? (second ? .17f : .22f) : .36f);
        var title = line(font, text, primary, room, titleHeight);
        var subtitle = line(font, text, text.english(), room, subtitleHeight);
        // Center the *ink* as a group. Long names shrink without pushing the subtitle far away.
        float gap = h * (.065f + text.style().leading() * .018f) * text.size();
        float center = h * .5f;
        if (title != null && subtitle != null) {
            drawLine(title, center - (subtitle.contentHeight() + gap) / 2, titleHeight, pose, buffers, light);
            drawLine(subtitle, center + (title.contentHeight() + gap) / 2, subtitleHeight, pose, buffers, light);
        } else if (title != null) drawLine(title, center, titleHeight, pose, buffers, light);
        else if (subtitle != null) drawLine(subtitle, center, subtitleHeight, pose, buffers, light);
        return arrowSize;
    }

    private static BoardLayout line(Font font, DirectionBoardBlock.Text text, String value, float width, float height) {
        if (value.isBlank()) return null;
        return BoardLayout.get(font, new BoardLayout.Face(BoardLayout.Mode.ROAD, width, height), value, text.size(), text.style());
    }

    private static void drawLine(BoardLayout line, float center, float height, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(.23, center - height / 2, 0);
        line.draw(pose, buffers, IVORY, light, false);
        pose.popPose();
    }

    private static void drawArrow(Arrow arrow, float x, float y, float size, PoseStack.Pose pose,
                                  VertexConsumer out, int light, int overlay) {
        int index = arrow.ordinal() - 1;
        float u = index % 4 * .25f;
        float v = index / 4 * .5f;
        float half = size / 2;
        vertex(out, pose, x - half, y - half, u, v, light, overlay);
        vertex(out, pose, x - half, y + half, u, v + .5f, light, overlay);
        vertex(out, pose, x + half, y + half, u + .25f, v + .5f, light, overlay);
        vertex(out, pose, x + half, y - half, u + .25f, v, light, overlay);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float u, float v,
                               int light, int overlay) {
        out.addVertex(pose, x, y, 0).setColor(255, 255, 255, 255).setUv(u, v)
                .setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, -1);
    }

    @Override
    public AABB getRenderBoundingBox(DirectionBoardBlock.Entity sign) {
        var pos = sign.getBlockPos();
        var state = sign.getBlockState();
        if (!(state.getBlock() instanceof DirectionBoardBlock block)) return new AABB(pos);
        var right = state.getValue(DirectionBoardBlock.FACING).getCounterClockWise();
        return new AABB(pos).minmax(new AABB(pos.relative(right, block.w - 1).above(block.h - 1)));
    }
}
