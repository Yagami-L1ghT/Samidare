package com.l1ght.samidare.client;

import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.board.WritableSignBlock;
import com.l1ght.samidare.board.WritableSignBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

public final class WritableSignRenderer implements com.l1ght.samidare.client.Renderer261<WritableSignBlockEntity> {
    private final Font font;

    public WritableSignRenderer(BlockEntityRendererProvider.Context context) {
        font = context.font();
    }

    @Override
    public void render(WritableSignBlockEntity sign, float tick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (sign.getLevel() == null) return;
        var state = sign.getBlockState();
        if (!(state.getBlock() instanceof WritableSignBlock block)) return;
        boolean housePrint = sign.text.isEmpty() && block.isTofu();
        if (!housePrint && sign.text.isBlank()) return;
        var pos = sign.getBlockPos();
        if (!block.anchor(sign.getLevel(), pos, state).equals(pos)) return;
        int length = block.length(sign.getLevel(), pos, state);
        double[] b = block.plane != null ? block.plane : block.face;
        var face = BoardLayout.Face.sign(block, length);
        float x0 = (float) (16 - b[3]) / 16, y0 = (float) (16 - b[4]) / 16;
        int color = 0xFF000000 | sign.color;
        int lit = sign.glowing || block.powered && state.getValue(BlockStateProperties.LIT) ? LightCoordsUtil.FULL_BRIGHT : light;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING))));
        pose.translate(.5, 1, (b[2] - .05) / 16 - .5 + block.mountInset(sign.getLevel(), pos, state));
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        if (block.isTofu() && length > 1) pose.translate(1, 0, 0);
        if (block.isTofu()) {
            lit = state.getValue(BlockStateProperties.LIT) ? LightCoordsUtil.FULL_BRIGHT : light;
            if (housePrint) TofuPrint.draw(pose.last(), buffers, Math.max(1, length - 1), lit);
            else BoardLayout.get(font, face, sign.text, sign.size, sign.style)
                    .draw(pose, buffers, color, lit, false);
            pose.popPose();
            return;
        }
        pose.translate(x0, y0, 0);
        if (block instanceof com.l1ght.samidare.board.MenuNorenBlock) {
            MenuNorenEditor.draw(font, sign.text, sign.style, pose, buffers, color, lit);
        } else BoardLayout.get(font, face, sign.text, sign.size, sign.style).draw(pose, buffers, color, lit, false);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(WritableSignBlockEntity sign) {
        var pos = sign.getBlockPos();
        var state = sign.getBlockState();
        if (!(state.getBlock() instanceof WritableSignBlock block) || sign.getLevel() == null)
            return new AABB(pos);
        if (block instanceof com.l1ght.samidare.board.MenuNorenBlock) return new AABB(pos);
        if (block.run == WritableSignBlock.Run.NONE) {
            var front = state.getValue(HorizontalDirectionalBlock.FACING);
            return block.mountInset(sign.getLevel(), pos, state) == 0 ? new AABB(pos)
                    : new AABB(pos).minmax(new AABB(pos.relative(front.getOpposite())));
        }
        return new AABB(pos).minmax(new AABB(pos.relative(block.forward(state), block.length(sign.getLevel(), pos, state) - 1)));
    }
}
