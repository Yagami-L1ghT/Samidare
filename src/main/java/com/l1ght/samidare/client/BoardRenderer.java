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
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;

public final class BoardRenderer implements com.l1ght.samidare.client.Renderer261<BoardBlockEntity> {
    private final Font font;

    public BoardRenderer(BlockEntityRendererProvider.Context context) {
        font = context.font();
    }

    @Override
    public void render(BoardBlockEntity board, float tick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        boolean lead = board.w > 0 && board.h > 0;
        if (!lead && board.drawing.empty()) return;
        var state = board.getBlockState();
        if (!state.hasProperty(HorizontalDirectionalBlock.FACING)) return;
        var facing = state.getValue(HorizontalDirectionalBlock.FACING);
        if (state.getBlock() instanceof StationSignBlock) {
            if (state.getValue(ClassroomBoardBlock.EDITED)) drawStation(board, pose, buffers, light, Shape.rotY(facing));
            return;
        }
        boolean standing = state.getBlock() instanceof StandingBoardBlock;
        boolean classroom = state.getBlock() instanceof ClassroomBoardBlock;
        if (!standing && !classroom && !(state.getBlock() instanceof BoardBlock)) return;
        Board.Kind kind = classroom ? Board.Kind.BLACK
                : standing ? ((StandingBoardBlock) state.getBlock()).kind : ((BoardBlock) state.getBlock()).kind;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(facing)));
        if (classroom) pose.translate(2.5 - 1.8 / 16, 29.6 / 16, 6.99 / 16);
        else pose.translate(.5, standing ? 3 : 1, standing ? -.76 / 16 : 6.99 / 16);
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        boolean raised = kind == Board.Kind.SIGN;
        if (raised && board.bg) drawBackground(board, pose, buffers);
        if (!board.drawing.empty() && !raised) {
            var area = BoardLayout.Face.board(classroom, false, standing ? 3 : 1, standing ? 2 : 1);
            DrawingAtlas.draw(board.drawing, pose.last(), buffers, light, area.w(), area.h());
            pose.translate(0, 0, -.001);
        }
        if (lead && !board.text.isBlank()) {
            var face = BoardLayout.Face.board(classroom, raised, board.w, board.h);
            BoardLayout.get(font, face, board.text, board.size, board.style).draw(pose, buffers, kind.ink, light, board.glowing);
        }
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

    private static void drawBackground(BoardBlockEntity board, PoseStack pose, MultiBufferSource buffers) {
        var matrix = pose.last().pose();
        var vertices = buffers.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads());
        int color = 0xFF000000 | board.color;
        vertices.addVertex(matrix, 0, 0, 0).setColor(color);
        vertices.addVertex(matrix, 0, board.h, 0).setColor(color);
        vertices.addVertex(matrix, board.w, board.h, 0).setColor(color);
        vertices.addVertex(matrix, board.w, 0, 0).setColor(color);
    }

    @Override
    public AABB getRenderBoundingBox(BoardBlockEntity board) {
        var pos = board.getBlockPos();
        var state = board.getBlockState();
        if (!state.hasProperty(HorizontalDirectionalBlock.FACING)) return new AABB(pos);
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
