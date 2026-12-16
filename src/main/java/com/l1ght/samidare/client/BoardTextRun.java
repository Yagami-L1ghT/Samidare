package com.l1ght.samidare.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

/** A positioned run of display-only type. The game font owns any code points outside the subset. */
final class BoardTextRun {
    private final BoardFonts.Face face;
    private final Style ink;
    private final int[] codes;
    private final float[] pen;
    private final float width;
    private int length;

    static float advance(BoardFonts.Face face, Font game, Style ink, int code) {
        int i = face.index(code);
        return i < 0 ? game.getSplitter().stringWidth(FormattedCharSequence.codepoint(code, ink))
                : face.advance(i, ink.isBold());
    }

    BoardTextRun(BoardFonts.Face face, Font game, Style ink, FormattedCharSequence line, int capacity, float tracking) {
        this.face = face;
        this.ink = ink.withUnderlined(false);
        codes = new int[capacity];
        pen = new float[capacity + 1];
        line.accept((index, style, code) -> {
            codes[length] = code;
            pen[length + 1] = pen[length] + advance(face, game, ink, code) + tracking;
            length++;
            return true;
        });
        width = pen[length] - tracking;
    }

    void draw(Font game, Matrix4f matrix, MultiBufferSource buffers, int color, int light, boolean underline) {
        float r = (color >> 16 & 255) / 255f, g = (color >> 8 & 255) / 255f, b = (color & 255) / 255f;
        VertexConsumer out = null;
        for (int n = 0; n < length; n++) {
            int code = codes[n];
            if (Character.isSpaceChar(code)) continue;
            int index = face.index(code);
            BakedGlyph glyph = index < 0 ? null : face.glyph(index);
            if (glyph == null) {
                // Never duplicate a pending built-in glyph in the game's font cache.
                if (index >= 0 && face.loading(index)) continue;
                // Missing characters, failed pages and capacity overflow use the game font.
                out = null;
                game.drawInBatch(FormattedCharSequence.codepoint(code, ink), pen[n], 0, color | 0xff000000, false,
                        matrix, buffers, Font.DisplayMode.POLYGON_OFFSET, 0, light);
                continue;
            }
            if (out == null) out = buffers.getBuffer(glyph.renderType(Font.DisplayMode.POLYGON_OFFSET));
            glyph.render(ink.isItalic(), pen[n], 0, matrix, out, r, g, b, 1, light);
            if (ink.isBold()) glyph.render(ink.isItalic(), pen[n] + .5f, 0, matrix, out, r, g, b, 1, light);
        }
        BakedGlyph rule = BoardFonts.rule();
        if (underline && width > 0 && rule != null) {
            if (out == null) out = buffers.getBuffer(rule.renderType(Font.DisplayMode.POLYGON_OFFSET));
            rule.renderEffect(new BakedGlyph.Effect(0, 9.4f, width, 8.9f, .01f, r, g, b, 1), matrix, out, light);
        }
    }
}
