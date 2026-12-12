package com.l1ght.samidare.client;

import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.board.DirectionBoardBlock;
import com.l1ght.samidare.board.DirectionBoardBlock.Arrow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

final class DirectionBoardRenderer implements BlockEntityRenderer<DirectionBoardBlock.Entity> {
    private static final RenderType ARROWS = RenderType.entityCutout(
            ResourceLocation.fromNamespaceAndPath("samidare", "textures/gui/direction_board_arrows.png"));
    private static final int IVORY = 0xFFF1EAD5;
    private final Font font;

    DirectionBoardRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    public void render(DirectionBoardBlock.Entity sign, float tick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var state = sign.getBlockState();
        if (!(state.getBlock() instanceof DirectionBoardBlock block)) return;
        var text = sign.text();
        String primary = text.primary().isBlank() ? text.secondary() : text.primary();
        boolean second = !text.primary().isBlank() && !text.secondary().isBlank();
        boolean english = !text.english().isBlank();
        if (primary.isBlank() && !english && text.arrow() == Arrow.NONE) return;

        float arrowSize = Math.min(block.h * .62f, block.w * .35f);
        float arrowCenter = block.w - .20f - arrowSize / 2;
        float textLeft = .23f;
        float textRight = text.arrow() == Arrow.NONE ? block.w - .23f : arrowCenter - arrowSize / 2 - .20f;

        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(state.getValue(DirectionBoardBlock.FACING))));
        pose.translate(.5, block.h, (DirectionBoardBlock.FACE_DEPTH - .025) / 16 - .5);
        pose.mulPose(Axis.ZP.rotationDegrees(180));

        float lineWidth = textRight - textLeft;
        if (second) {
            float lineHeight = block.h * .25f;
            float scale = Math.min(lineHeight / font.lineHeight,
                    lineWidth / Math.max(font.width(primary), font.width(text.secondary())));
            drawLine(primary, textLeft, block.h * (english ? .28f : .34f), scale, pose, buffers, light);
            drawLine(text.secondary(), textLeft, block.h * (english ? .52f : .66f), scale, pose, buffers, light);
            drawLine(text.english(), textLeft, block.h * .77f, lineWidth, block.h * .17f, pose, buffers, light);
        } else {
            boolean twoLines = !primary.isBlank() && english;
            drawLine(primary, textLeft, block.h * (twoLines ? .36f : .5f), lineWidth,
                    block.h * (twoLines ? .43f : .57f), pose, buffers, light);
            drawLine(text.english(), textLeft, block.h * (twoLines ? .73f : .5f), lineWidth,
                    block.h * (twoLines ? .22f : .36f), pose, buffers, light);
        }
        if (text.arrow() != Arrow.NONE) {
            drawArrow(text.arrow(), arrowCenter, block.h * .5f, arrowSize, pose.last(), buffers, light, overlay);
        }
        pose.popPose();
    }

    private void drawLine(String text, float left, float center, float width, float height,
                          PoseStack pose, MultiBufferSource buffers, int light) {
        if (text.isBlank()) return;
        float scale = Math.min(height / font.lineHeight, width / Math.max(1, font.width(text)));
        drawLine(text, left, center, scale, pose, buffers, light);
    }

    private void drawLine(String text, float left, float center, float scale, PoseStack pose,
                          MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(left, center - font.lineHeight * scale / 2, 0);
        pose.scale(scale, scale, scale);
        font.drawInBatch(text, 0, 0, IVORY, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }

    private static void drawArrow(Arrow arrow, float x, float y, float size, PoseStack.Pose pose,
                                  MultiBufferSource buffers, int light, int overlay) {
        int index = arrow.ordinal() - 1;
        float u = index % 4 * .25f;
        float v = index / 4 * .5f;
        float half = size / 2;
        var out = buffers.getBuffer(ARROWS);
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
