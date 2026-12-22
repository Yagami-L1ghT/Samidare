package com.l1ght.samidare.client.music;

import com.l1ght.samidare.client.music.mixin.Mp3GlyphAccess;
import com.l1ght.samidare.client.terminal.mixin.TerminalFontAccess;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** A true sliding crop in model coordinates, including half-glyphs at the LCD border. */
public final class LcdTitle {
    private static final float SPEED = .28f; // Font pixels per tick, about one letter per second.
    private static final float HOLD = 28f;

    private LcdTitle() {}

    static float offset(float age, float overflow) {
        if (overflow <= 0) return 0;
        float travel = overflow / SPEED;
        float phase = Math.max(0, age) % (2 * (travel + HOLD));
        if (phase < HOLD) return 0;
        phase -= HOLD;
        if (phase < travel) return phase * SPEED;
        phase -= travel;
        if (phase < HOLD) return overflow;
        return Math.max(0, overflow - (phase - HOLD) * SPEED);
    }

    public static void render(Font font, String title, float age, float start, float end,
                              int color, Matrix4f pose, MultiBufferSource buffers) {
        int width = font.width(title);
        if (width <= end-start) {
            font.drawInBatch(title, start, 0, color, false, pose, buffers, Font.DisplayMode.NORMAL, 0, LightCoordsUtil.FULL_BRIGHT);
            return;
        }
        if (font.isBidirectional()) title = font.bidirectionalShaping(title);
        var set = ((TerminalFontAccess) font).samidare$getFonts().glyphs(net.minecraft.network.chat.FontDescription.DEFAULT);
        float x = start - offset(age, width + 1 - end + start);
        for (int i = 0; i < title.length() && x < end + 2;) {
            int cp = title.codePointAt(i);
            i += Character.charCount(cp);
            var glyph = set.getGlyph(cp);
            if (!(glyph instanceof Mp3GlyphAccess uv)) { x+=glyph.info().getAdvance(); continue; }
            float left = x + uv.samidare$left(), right = x + uv.samidare$right();
            float a = Math.max(start, left), b = Math.min(end, right);
            if (!Character.isWhitespace(cp) && b > a) {
                float u0 = Mth.lerp((a-left)/(right-left), uv.samidare$u0(), uv.samidare$u1());
                float u1 = Mth.lerp((b-left)/(right-left), uv.samidare$u0(), uv.samidare$u1());
                var sink = buffers.getBuffer(uv.samidare$types().select(Font.DisplayMode.NORMAL));
                add(sink, pose, a, uv.samidare$up(), u0, uv.samidare$v0(), color);
                add(sink, pose, a, uv.samidare$down(), u0, uv.samidare$v1(), color);
                add(sink, pose, b, uv.samidare$down(), u1, uv.samidare$v1(), color);
                add(sink, pose, b, uv.samidare$up(), u1, uv.samidare$v0(), color);
            }
            x += glyph.info().getAdvance();
        }
    }

    private static void add(VertexConsumer sink, Matrix4f pose, float x, float y, float u, float v, int color) {
        sink.addVertex(pose, x, y, 0).setColor(color).setUv(u, v).setLight(LightCoordsUtil.FULL_BRIGHT);
    }
}
