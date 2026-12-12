package com.l1ght.samidare.client;

import com.l1ght.samidare.board.Board;
import com.l1ght.samidare.board.BoardBlock;
import com.l1ght.samidare.board.BoardBlockEntity;
import com.l1ght.samidare.board.ClassroomBoardBlock;
import com.l1ght.samidare.board.StandingBoardBlock;
import com.l1ght.samidare.board.StationSignBlock;
import com.l1ght.samidare.block.Shape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;

public final class BoardRenderer implements BlockEntityRenderer<BoardBlockEntity> {
    private final Font font;

    public BoardRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    public void render(BoardBlockEntity board, float tick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (board.w == 0 || board.h == 0) return;
        var state = board.getBlockState();
        var facing = state.getValue(HorizontalDirectionalBlock.FACING);
        if (state.getBlock() instanceof StationSignBlock) {
            if (state.getValue(ClassroomBoardBlock.EDITED)) drawStation(board, pose, buffers, light, Shape.rotY(facing));
            return;
        }
        boolean standing = state.getBlock() instanceof StandingBoardBlock;
        boolean classroom = state.getBlock() instanceof ClassroomBoardBlock;
        Board.Kind kind = classroom ? Board.Kind.BLACK
                : standing ? ((StandingBoardBlock) state.getBlock()).kind : ((BoardBlock) state.getBlock()).kind;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(facing)));
        if (classroom) pose.translate(2.5 - 1.8 / 16, 29.6 / 16, 6.99 / 16);
        else pose.translate(.5, standing ? 3 : 1, standing ? -.76 / 16 : 6.99 / 16);
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        if (kind == Board.Kind.SIGN) drawSign(board, pose, buffers, light);
        else drawBoard(board, kind, pose, buffers, light, classroom ? 2.775f : board.w, classroom ? 1.5125f : board.h);
        pose.popPose();
    }

    private void drawStation(BoardBlockEntity board, PoseStack pose, MultiBufferSource buffers, int light, int rotation) {
        if (board.text.isBlank()) return;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-rotation));
        pose.translate(-.5, 0, -.5);
        StationSignTexture.draw(board.text, board.size, pose.last(), buffers, light);
        pose.popPose();
    }

    private void drawSign(BoardBlockEntity board, PoseStack pose, MultiBufferSource buffers, int light) {
        if (board.bg) {
            var matrix = pose.last().pose();
            var vertices = buffers.getBuffer(RenderType.debugQuads());
            int color = 0xFF000000 | board.color;
            vertices.vertex(matrix, 0, 0, 0).color(color).endVertex();
            vertices.vertex(matrix, 0, board.h, 0).color(color).endVertex();
            vertices.vertex(matrix, board.w, board.h, 0).color(color).endVertex();
            vertices.vertex(matrix, board.w, 0, 0).color(color).endVertex();
        }
        int[] characters = board.text.codePoints().toArray();
        for (int index = 0; index < characters.length && index < board.w / board.h; index++) {
            if (Character.isWhitespace(characters[index])) continue;
            SignGlyphs.draw(characters[index], index * board.h, board.size, board.h, board.glowing, light, pose.last(), buffers);
        }
    }

    private void drawBoard(BoardBlockEntity board, Board.Kind kind, PoseStack pose, MultiBufferSource buffers, int light,
            float widthBlocks, float heightBlocks) {
        float scale = board.size / 16f;
        int width = (int) ((widthBlocks - .16) / scale);
        pose.translate(.08, .08, 0);
        pose.scale(scale, scale, scale);
        float lineY = 0;
        float limit = (heightBlocks - .16f) / scale;
        for (var line : font.split(Component.literal(board.text), width)) {
            if (lineY + 9 > limit) break;
            font.drawInBatch(line, 0, lineY, 0xFF000000 | kind.ink, false, pose.last().pose(), buffers,
                    Font.DisplayMode.NORMAL, 0, light);
            lineY += 10;
        }
    }

    @Override
    public AABB getRenderBoundingBox(BoardBlockEntity board) {
        var pos = board.getBlockPos();
        var state = board.getBlockState();
        if (state.getBlock() instanceof StationSignBlock) {
            var facing = state.getValue(HorizontalDirectionalBlock.FACING);
            return new AABB(pos).minmax(new AABB(pos.relative(facing.getClockWise()).above()));
        }
        if (state.getBlock() instanceof ClassroomBoardBlock) {
            var facing = state.getValue(HorizontalDirectionalBlock.FACING);
            return new AABB(pos).minmax(new AABB(pos.relative(facing.getClockWise(), 2).above()));
        }
        boolean standing = state.getBlock() instanceof StandingBoardBlock;
        var right = Board.right(state.getValue(HorizontalDirectionalBlock.FACING));
        var last = pos.relative(right, Math.max(0, board.w - 1)).above(standing ? 2 : 0).below(standing ? 0 : Math.max(0, board.h - 1));
        return new AABB(pos).minmax(new AABB(last));
    }
}
