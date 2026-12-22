package com.l1ght.samidare.client;

import com.l1ght.samidare.board.BoardStyle;
import com.l1ght.samidare.board.WritableSignBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

/** All distances are in blocks. A preview and its placed face use exactly the same plan. */
final class BoardLayout {
    enum Mode { CHALK, PRINT, COLUMN, LETTERS, ROAD, FASCIA, CAPTION, SHOP }
    record Face(Mode mode, float w, float h) {
        static Face board(boolean classroom, boolean raised, int width, int height) {
            if (raised) return new Face(Mode.LETTERS, width, height);
            return new Face(Mode.CHALK, classroom ? 2.775f : width, classroom ? 1.5125f : height);
        }
        static Face sign(WritableSignBlock block, int length) {
            double[] b = block.plane != null ? block.plane : block.face;
            float w = (float)(b[3] - b[0]) / 16, h = (float)(b[4] - b[1]) / 16;
            boolean vertical = block.run == WritableSignBlock.Run.VERTICAL || block.run == WritableSignBlock.Run.NONE && h > w * 1.5f;
            if (block.run == WritableSignBlock.Run.HORIZONTAL) w += length - 1;
            if (block.isTofu()) return new Face(Mode.FASCIA, Math.max(1, length - 1), 1); // Ochre product panel
            if (block.run == WritableSignBlock.Run.VERTICAL) h += length - 1;
            return new Face(vertical ? Mode.COLUMN : Mode.PRINT, w, h);
        }
        int defaultAlign() { return mode == Mode.PRINT || mode == Mode.COLUMN || mode == Mode.FASCIA || mode == Mode.CAPTION || mode == Mode.SHOP ? BoardStyle.CENTER : BoardStyle.LEFT; }
    }
    private record Key(Font font, Language language, Face face, String text, float size, BoardStyle format) {}
    private record Run(FormattedCharSequence text, BoardTextRun display, float x, float y, float scale) {
        Run(FormattedCharSequence text, float x, float y, float scale) { this(text, null, x, y, scale); }
    }
    private record Letter(int code, float x, float y, float slot) {}
    private static final Map<Key, BoardLayout> CACHE = new LinkedHashMap<>(64, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, BoardLayout> entry) { return size() > 128; }
    };
    private final List<Run> runs = new ArrayList<>();
    private final List<Letter> letters = new ArrayList<>();
    private final Font font;
    private final Face face;
    private final Style ink;
    private final BoardFonts.Face display;
    private final int align;
    private final float tracking, leading, size, overhang;
    private BoardLayout caption, title;
    private int rows;
    private float contentHeight;
    float contentHeight() { return contentHeight; }
    private boolean reduced;
    int rows() { return rows; }
    boolean reduced() { return reduced; }
    static void clear() { CACHE.clear(); }
    static BoardLayout get(Font font, Face face, String text, float size, BoardStyle style) {
        return CACHE.computeIfAbsent(new Key(font, Language.getInstance(), face, text, size, style), BoardLayout::new);
    }
    private BoardLayout(Key key) {
        font = key.font;
        face = key.face;
        var format = key.format;
        display = face.mode == Mode.LETTERS ? null : BoardFonts.face(format.typeface());
        size = key.size;
        align = format.alignment(face.defaultAlign());
        tracking = format.tracking() * .5f;
        leading = format.leading();
        ink = Style.EMPTY.withBold(face.mode == Mode.SHOP || format.has(BoardStyle.BOLD)).withItalic(format.has(BoardStyle.ITALIC))
                .withUnderlined(format.has(BoardStyle.UNDERLINE));
        overhang = ink.isItalic() ? 2 : 0;
        if (key.text.isBlank()) return;
        switch (face.mode) {
            case FASCIA -> fascia(key);
            case CAPTION, SHOP -> panelRow(key.text);
            case CHALK -> chalk(key.text);
            case PRINT, ROAD -> printed(key.text);
            case COLUMN -> columns(key.text);
            case LETTERS -> raised(key.text);
        }
    }
    // Old single-line signs retain the shop name. Extra hard returns remain readable as spaces.
    private void fascia(Key key) {
        int split = key.text.indexOf('\n');
        String top = split < 0 ? WritableSignBlock.HOUSE_CAPTION : key.text.substring(0, split);
        String name = key.text.substring(split + 1).replace('\n', ' ');
        caption = new BoardLayout(new Key(font, key.language, new Face(Mode.CAPTION, face.w, .19f), top, size, key.format));
        title = new BoardLayout(new Key(font, key.language, new Face(Mode.SHOP, face.w, .42f), name, size, key.format));
        rows = 2;
        reduced = caption.reduced || title.reduced;
    }
    private void panelRow(String text) {
        // Reserve a whole slot per glyph, never cut a character at a mullion.
        int panels = (int)face.w, count = text.codePointCount(0, text.length());
        int slots = Math.max(face.mode == Mode.CAPTION ? 3 : 2, (count + panels - 1) / panels);
        int used = (count + slots - 1) / slots;
        int start = (panels - used) * (align - 1) / 2;
        float slot = .88f / slots;
        float scale = face.h / height(1);
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            scale = Math.min(scale, slot / Math.max(1, advance(cp) + overhang + 1 + tracking));
            i += Character.charCount(cp);
        }
        reduced = scale < face.h / height(1);
        scale *= size;
        for (int i = 0, n = 0; i < text.length(); n++) {
            int end = i + Character.charCount(text.codePointAt(i));
            float x = start + n / slots + .06f + n % slots * slot;
            line(text.substring(i, end), x, (face.h - height(1) * scale) / 2, slot, scale);
            i = end;
        }
    }
    private void drawFascia(PoseStack pose, MultiBufferSource buffers, int color, int light, SignGlyphs.Finish finish) {
        pose.pushPose();
        // The caption follows the tangent between model heights 9 and 11. Proof is unfolded.
        boolean proof = finish == SignGlyphs.Finish.PROOF;
        pose.translate(0, .375, proof ? 0 : .01);
        if (!proof) pose.mulPose(com.mojang.math.Axis.XP.rotation((float)-Math.atan(.16)));
        pose.translate(0, -caption.face.h / 2, 0);
        caption.draw(pose, buffers, color, light, finish);
        pose.popPose();
        pose.pushPose();
        pose.translate(0, .49f + leading * .009f, 0);
        title.draw(pose, buffers, color, light, finish);
        pose.popPose();
    }
    private float offset(float room) {
        return Math.max(0, room) * (align - 1) * .5f;
    }
    private float advance(int code) {
        return display == null ? font.getSplitter().stringWidth(FormattedCharSequence.codepoint(code, ink))
                : BoardTextRun.advance(display, font, ink, code);
    }
    private FormattedCharSequence styled(String text) { return Component.literal(text).setStyle(ink).getVisualOrderText(); }
    private float width(String line) {
        float total = tracking * Math.max(0, line.codePointCount(0, line.length()) - 1) + overhang;
        if (display == null) return total + font.getSplitter().stringWidth(styled(line));
        for (int i = 0; i < line.length();) {
            int code = line.codePointAt(i);
            total += advance(code);
            i += Character.charCount(code);
        }
        return total;
    }
    private void line(String value, float x, float y, float width, float scale) {
        if (value.isEmpty()) return;
        float left = x + offset(width - width(value) * scale) + overhang * .5f * scale;
        var sequence = styled(value);
        if (display != null) {
            runs.add(new Run(null, new BoardTextRun(display, font, ink, sequence, value.length(), tracking), left, y, scale));
            return;
        }
        // The common zero-tracking case stays one draw per line, including all three styles.
        if (tracking == 0) {
            runs.add(new Run(sequence, left, y, scale));
            return;
        }
        float[] cursor = {left};
        sequence.accept((index, style, code) -> {
            var glyph = FormattedCharSequence.codepoint(code, style);
            runs.add(new Run(glyph, cursor[0], y, scale));
            cursor[0] += (font.getSplitter().stringWidth(glyph) + tracking) * scale;
            return true;
        });
    }
    private float rowPitch() { return 10 + (ink.isUnderlined() ? 1 : 0) + leading; }
    private float height(int count) { return 9 + (ink.isUnderlined() ? 1 : 0) + (count - 1) * rowPitch(); }
    private void chalk(String text) {
        float w = face.w - .16f, h = face.h - .16f;
        // Measure each codepoint once, then find the largest readable wrap that fits BOTH axes.
        var advances = new HashMap<Integer, Float>();
        var splitter = new StringSplitter((c, s) -> advances.computeIfAbsent(c,
                code -> advance(code) + tracking));
        float low = 0, high = size / 16;
        var wrapped = new ArrayList<String>();
        for (int pass = 0; pass < 13; pass++) {
            float scale = pass == 0 ? high : (low + high) / 2;
            int width = Math.max(1, (int)(w / scale - overhang + tracking));
            int[] count = {0};
            splitter.splitLines(text, width, ink, false, (s, start, end) -> count[0]++);
            if (height(count[0]) * scale <= h && advances.values().stream().allMatch(a -> a <= width)) {
                low = scale;
                if (pass == 0) break;
            } else high = scale;
        }
        // Even a document made entirely of newlines has a finite, nonzero scale.
        float scale = low > 0 ? low : Math.min(high, h / height(text.length() + 1));
        splitter.splitLines(text, Math.max(1, (int)(w / scale - overhang + tracking)), ink, false,
                (s, start, end) -> appendLine(wrapped, text, start, end));
        rows = wrapped.size();
        for (var row : wrapped) scale = Math.min(scale, w / Math.max(1, width(row)));
        reduced = scale < size / 16 - .00001f;
        for (int i = 0; i < rows; i++) line(wrapped.get(i), .08f, .08f + i * rowPitch() * scale, w, scale);
    }
    private static void appendLine(List<String> wrapped, String text, int start, int end) {
        String row = text.substring(start, end);
        // Keep CJK punctuation with its neighbour, but never cross a player's hard return.
        if (start > 0 && text.charAt(start - 1) != '\n' && !wrapped.isEmpty() && !row.isEmpty()) {
            String prev = wrapped.get(wrapped.size()-1);
            if (!prev.isEmpty()) {
                int take = 0;
                while (take < Math.min(2, row.length()) && "，。、！？；：）》」』】…”.!?,;:)]".indexOf(row.charAt(take)) >= 0) take++;
                if (take > 0) {
                    wrapped.set(wrapped.size() - 1, prev + row.substring(0, take));
                    row = row.substring(take);
                    if (row.isEmpty()) return;
                } else if (prev.length() > 1 && "（《「『【“([".indexOf(prev.charAt(prev.length() - 1)) >= 0) {
                    wrapped.set(wrapped.size() - 1, prev.substring(0, prev.length() - 1));
                    row = prev.charAt(prev.length() - 1) + row;
                }
            }
        }
        wrapped.add(row);
    }
    private void printed(String text) {
        var lines = text.split("\n", -1);
        rows = lines.length;
        float margin = face.mode == Mode.ROAD ? 0 : Math.min(face.w, face.h) * .08f;
        float w = face.w - 2 * margin, h = face.h - 2 * margin;
        float preferred = h / (face.mode == Mode.ROAD ? height(rows) : height(rows) + 1);
        float scale = preferred;
        for (var value : lines) scale = Math.min(scale, w / Math.max(1, width(value)));
        // Scale the fitted text, not the box: even a width-limited shop name responds to the slider.
        reduced = scale < preferred;
        scale *= size;
        contentHeight = height(rows) * scale;
        float top = (face.h - contentHeight) * .5f;
        for (int i = 0; i < rows; i++) line(lines[i], margin, top + i * rowPitch() * scale, w, scale);
    }
    private void columns(String text) {
        var columns = text.split("\n", -1);
        float margin = Math.min(face.w, face.h) * .08f;
        float w = face.w - 2 * margin, h = face.h - 2 * margin;
        float widest = 9;
        for (String col : columns) {
            rows = Math.max(rows, col.codePointCount(0, col.length()));
            for (int i = 0; i < col.length();) {
                int c = col.codePointAt(i);
                widest = Math.max(widest, advance(c) + overhang);
                i += Character.charCount(c);
            }
        }
        float pitch = 10 + (ink.isUnderlined() ? 1 : 0) + tracking, stride = widest + 1 + leading;
        float tw = widest + (columns.length - 1) * stride, th = 10 + (rows - 1) * pitch;
        float scale = Math.min(w / tw, h / th) * size;
        float x = margin + offset(w - tw * scale);
        for (int n = 0; n < columns.length; n++) {
            String col = columns[n];
            float y = (face.h - (10 + (col.codePointCount(0, col.length()) - 1) * pitch) * scale) / 2;
            for (int i = 0; i < col.length();) {
                int c = col.codePointAt(i);
                var glyph = FormattedCharSequence.codepoint(c, ink);
                float left = x + ((columns.length - 1 - n) * stride + (widest - advance(c)) / 2) * scale;
                runs.add(display == null ? new Run(glyph, left, y, scale)
                        : new Run(null, new BoardTextRun(display, font, ink, glyph, 1, 0), left, y, scale));
                y += pitch * scale;
                i += Character.charCount(c);
            }
        }
    }
    private void raised(String text) {
        // Preserve the original one-slot-per-block relief for existing short shop signs.
        var lines = text.split("\n", -1);
        rows = lines.length;
        int max = 1;
        for (String line : lines) max = Math.max(max, line.codePointCount(0, line.length()));
        float dx = Math.max(size, 1 + tracking / 10), dy = Math.max(size, 1 + leading / 10);
        float slot = Math.min(face.w / (1 + (max - 1) * dx), face.h / (1 + (rows - 1) * dy));
        reduced = slot < face.h / rows;
        float y = (face.h - (1 + (rows - 1) * dy) * slot) / 2;
        for (String line : lines) {
            float x = offset(face.w - (1 + (line.codePointCount(0, line.length()) - 1) * dx) * slot);
            for (int i = 0; i < line.length();) {
                int c = line.codePointAt(i);
                if (!Character.isWhitespace(c)) letters.add(new Letter(c, x, y, slot));
                x += dx * slot;
                i += Character.charCount(c);
            }
            y += dy * slot;
        }
    }
    void drawPreview(PoseStack pose, MultiBufferSource buffers, int color) {
        draw(pose, buffers, color, LightTexture.FULL_BRIGHT, SignGlyphs.Finish.PROOF);
    }
    void draw(PoseStack pose, MultiBufferSource buffers, int color, int light, boolean glow) {
        draw(pose, buffers, color, light, glow ? SignGlyphs.Finish.GLOW : SignGlyphs.Finish.PAINT);
    }
    private void draw(PoseStack pose, MultiBufferSource buffers, int color, int light, SignGlyphs.Finish finish) {
        if (caption != null) drawFascia(pose, buffers, color, light, finish);
        if (!runs.isEmpty()) {
            var matrix = new Matrix4f();
            for (var run : runs) {
                matrix.set(pose.last().pose()).translate(run.x, run.y, 0).scale(run.scale);
                if (run.display != null) run.display.draw(font, matrix, buffers, color, light, ink.isUnderlined());
                else font.drawInBatch(run.text, 0, 0, color | 0xFF000000, false, matrix, buffers,
                        Font.DisplayMode.POLYGON_OFFSET, 0, light);
            }
        }
        for (var letter : letters) {
            pose.pushPose();
            pose.translate(0, letter.y, 0);
            SignGlyphs.draw(letter.code, letter.x, size, letter.slot, finish, light, pose.last(), buffers);
            pose.popPose();
        }
    }
}
