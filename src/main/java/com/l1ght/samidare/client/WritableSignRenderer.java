package com.l1ght.samidare.client;

import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.board.WritableSignBlock;
import com.l1ght.samidare.board.WritableSignBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

public final class WritableSignRenderer implements BlockEntityRenderer<WritableSignBlockEntity> {
    private final Font font;

    public WritableSignRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    public void render(WritableSignBlockEntity sign, float tick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (sign.text.isBlank() || sign.getLevel() == null) return;
        var state = sign.getBlockState();
        if (!(state.getBlock() instanceof WritableSignBlock block)) return;
        var pos = sign.getBlockPos();
        if (!block.anchor(sign.getLevel(), pos, state).equals(pos)) return;
        int length = block.length(sign.getLevel(), pos, state);
        double[] b = block.plane != null ? block.plane : block.face;
        boolean vertical = block.run == WritableSignBlock.Run.VERTICAL
                || block.run == WritableSignBlock.Run.NONE && b[4] - b[1] > 1.5 * (b[3] - b[0]);
        float x0 = (float) (16 - b[3]) / 16, x1 = (float) (16 - b[0]) / 16;
        float y0 = (float) (16 - b[4]) / 16, y1 = (float) (16 - b[1]) / 16;
        if (block.run == WritableSignBlock.Run.HORIZONTAL) x1 += length - 1;
        if (block.run == WritableSignBlock.Run.VERTICAL) y1 += length - 1;
        float margin = Math.min(x1 - x0, y1 - y0) * .08f;
        x0 += margin; x1 -= margin; y0 += margin; y1 -= margin;
        int color = 0xFF000000 | sign.color;
        int lit = sign.glowing || block.powered && state.getValue(BlockStateProperties.LIT) ? LightTexture.FULL_BRIGHT : light;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING))));
        pose.translate(.5, 1, (b[2] - .05) / 16 - .5 + block.mountInset(sign.getLevel(), pos, state));
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        if (vertical) drawColumn(sign, pose, buffers, x0, x1, y0, y1, color, lit);
        else drawLines(sign, pose, buffers, x0, x1, y0, y1, color, lit);
        pose.popPose();
    }

    private void drawLines(WritableSignBlockEntity sign, PoseStack pose, MultiBufferSource buffers,
            float x0, float x1, float y0, float y1, int color, int light) {
        String[] lines = sign.text.split("\n");
        int widest = 1;
        for (String line : lines) widest = Math.max(widest, font.width(line));
        float scale = Math.min((y1 - y0) * sign.size / (lines.length * 10f), (x1 - x0) / widest);
        float top = (y0 + y1) / 2 - lines.length * 10 * scale / 2;
        for (int index = 0; index < lines.length; index++) {
            pose.pushPose();
            pose.translate((x0 + x1) / 2 - font.width(lines[index]) * scale / 2, top + index * 10 * scale + scale, 0);
            pose.scale(scale, scale, scale);
            font.drawInBatch(lines[index], 0, 0, color, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, light);
            pose.popPose();
        }
    }

    private void drawColumn(WritableSignBlockEntity sign, PoseStack pose, MultiBufferSource buffers,
            float x0, float x1, float y0, float y1, int color, int light) {
        int[] characters = sign.text.replace("\n", "").codePoints().toArray();
        if (characters.length == 0) return;
        float cell = (y1 - y0) / characters.length;
        float scale = Math.min(cell * sign.size / 10f, (x1 - x0) * sign.size / 9f);
        float top = (y0 + y1) / 2 - characters.length * cell / 2;
        for (int index = 0; index < characters.length; index++) {
            String glyph = Character.toString(characters[index]);
            pose.pushPose();
            pose.translate((x0 + x1) / 2 - font.width(glyph) * scale / 2, top + index * cell + (cell - 8 * scale) / 2, 0);
            pose.scale(scale, scale, scale);
            font.drawInBatch(glyph, 0, 0, color, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, light);
            pose.popPose();
        }
    }

    @Override
    public AABB getRenderBoundingBox(WritableSignBlockEntity sign) {
        var pos = sign.getBlockPos();
        var state = sign.getBlockState();
        if (!(state.getBlock() instanceof WritableSignBlock block) || sign.getLevel() == null)
            return new AABB(pos);
        if (block.run == WritableSignBlock.Run.NONE) {
            var front = state.getValue(HorizontalDirectionalBlock.FACING);
            return block.mountInset(sign.getLevel(), pos, state) == 0 ? new AABB(pos)
                    : new AABB(pos).minmax(new AABB(pos.relative(front.getOpposite())));
        }
        return new AABB(pos).minmax(new AABB(pos.relative(block.forward(state), block.length(sign.getLevel(), pos, state) - 1)));
    }
}
