package com.l1ght.samidare.client;

import com.l1ght.samidare.board.BoardStyle;
import com.l1ght.samidare.client.BoardPaper.Key;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Compact controls shared by free text and fixed-slot direction boards. */
abstract class BoardFormattingScreen extends Screen {
    protected BoardStyle style;
    protected float size;
    protected int left, top, panel, bottom;
    private final Key[] align = new Key[3];
    private final Key[] effects = new Key[3];
    private final Knob[] sliders = new Knob[3];
    private int fallback;
    private Key typeface;
    protected static final String[] FONTS = {"game", "sans", "mincho", "hand", "dot"};
    private final float initialSize;
    private static final String[] ALIGN = {"left", "center", "right"};
    private static final String[] EFFECTS = {"bold", "italic", "underline"};
    private static final String[] MARK = {"B", "I", "U"};
    protected final BoardPaper paper = new BoardPaper();

    BoardFormattingScreen(Component title, BoardStyle style, float size, float initialSize) {
        super(title);
        this.style = style;
        this.size = size;
        this.initialSize = initialSize;
    }
    protected static Component label(String name, Object... args) {
        return Component.translatable("screen.samidare.layout." + name, args);
    }
    protected void panel(int desiredHeight) {
        panel = Math.min(460, width - 26);
        left = (width - panel) / 2;
        int h = Math.min(desiredHeight, height - 43);
        top = (height - h + 14) / 2;
        bottom = top + h;
    }
    @Override public void extractBackground(GuiGraphicsExtractor g, int x, int y, float tick) {
        super.extractBackground(g, x, y, tick);
        BoardPaper.clipboard(g, left - 8, top - 21, left + panel + 8, bottom + 7);
        BoardPaper.heading(g, font, title, left, top - 14, false);
    }
    @Override protected void extractMenuBackground(GuiGraphicsExtractor g) {
        // Keep the world's blur and NeoForge background event, but no dark menu wash.
    }
    protected void controls(int y, int defaultAlign, boolean rich, Runnable save) {
        fallback = defaultAlign;
        int reset = Math.min(64, panel / 5), button = 23;
        int column = (panel - reset - 5 - (rich ? button * 3 + 4 : 0)) / 3;
        for (int i = 0; i < 3; i++) {
            int n = i;
            align[i] = addRenderableWidget(new Key(left + i * column, y, column - 2, 18, label(ALIGN[i]), b -> {
                style = style.align(n + 1 == fallback ? 0 : n + 1);
                refresh();
            }).icon(i));
            if (rich) {
                var mark = Component.literal(MARK[i]).withStyle(s -> s.withItalic(n == 1).withBold(n == 0).withUnderlined(n == 2));
                effects[i] = addRenderableWidget(new Key(left + column * 3 + 2 + i * button, y, button - 2, 18, mark, b -> {
                    style = style.toggle(BoardStyle.BOLD << n);
                    refresh();
                }));
                effects[i].setTooltip(Tooltip.create(label(EFFECTS[i])));
            }
        }
        addRenderableWidget(new Key(left + panel - reset, y, reset, 18, label("reset"), b -> {
            style = BoardStyle.DEFAULT;
            size = initialSize;
            for (Knob slider : sliders) slider.restore();
            refresh();
        }));
        int span = (panel + 3) / 3;
        sliders[0] = addRenderableWidget(new Knob(left, y + 21, span - 3, 0, 10, 100));
        sliders[1] = addRenderableWidget(new Knob(left + span, y + 21, span - 3, 1, BoardStyle.MIN_TRACK, BoardStyle.MAX_TRACK));
        sliders[2] = addRenderableWidget(new Knob(left + 2 * span, y + 21, panel - 2 * span, 2, BoardStyle.MIN_LEAD, BoardStyle.MAX_LEAD));
        int fontWidth = rich ? Math.min(154, panel / 3 + 6) : 0;
        int half = (panel - 4 - (rich ? fontWidth + 4 : 0)) / 2;
        if (rich) {
            typeface = addRenderableWidget(new Key(left + half + 4, bottom - 20, fontWidth, 20, Component.empty(), b -> {
                int next = Math.floorMod(style.typeface() + (net.minecraft.client.Minecraft.getInstance().hasShiftDown() ? -1 : 1), FONTS.length);
                style = style.typeface(next);
                refresh();
            }));
            typeface.setTooltip(Tooltip.create(label("font.tip")));
        }
        addRenderableWidget(new Key(left, bottom - 20, half, 20, Component.translatable("gui.done"), b -> save.run()).icon(Key.DONE));
        addRenderableWidget(new Key(left + panel - half, bottom - 20, half, 20, Component.translatable("gui.cancel"), b -> onClose()).icon(Key.CANCEL));
        refresh();
    }
    private void refresh() {
        if (typeface != null) typeface.setMessage(label("font." + FONTS[style.typeface()]));
        for (int i = 0; i < 3; i++) {
            align[i].selected(style.alignment(fallback) == i + 1);
            if (effects[i] != null) effects[i].selected(style.has(BoardStyle.BOLD << i));
        }
    }
    private final class Knob extends AbstractSliderButton {
        final int kind, min, max;
        Knob(int x, int y, int w, int kind, int min, int max) {
            super(x, y, w, 18, Component.empty(), 0);
            this.kind = kind;
            this.min = min;
            this.max = max;
            restore();
        }
        int setting() { return kind == 0 ? Math.round(size * 100) : kind == 1 ? style.tracking() : style.leading(); }
        void restore() {
            value = (setting() - min) / (double)(max - min);
            updateMessage();
        }
        @Override public void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float tick) {
            int x = getX(), y = getY(), thumb = x + 4 + (int)(value * (width - 8));
            boolean hot = isHoveredOrFocused();
            int ink = hot ? BoardPaper.SEAL : BoardPaper.INK;
            if (font.width(getMessage()) <= width) {
                g.text(font, getMessage(), x + (width - font.width(getMessage())) / 2, y, ink, false);
            } else BoardPaper.scrolling(g, font, getMessage(), x, y, x + width, y + 9, ink);
            g.fill(x + 4, y + 13, x + width - 4, y + 15, hot ? BoardPaper.PENCIL : 0xFFAB9E82);
            g.fill(thumb - 4, y + 10, thumb + 4, y + 18, 0xFF803125);
            g.fill(thumb - 3, y + 11, thumb + 3, y + 17, hot ? 0xFFEB6844 : 0xFFC74B33);
            g.fill(thumb - 1, y + 12, thumb + 1, y + 16, 0xFFFFF3CF);
        }
        @Override protected void applyValue() {
            int v = min + (int)Math.round(value * (max - min));
            if (kind == 0) size = v / 100f;
            else style = style.spacing(kind == 1, v);
        }
        @Override protected void updateMessage() {
            if (kind == 0) setMessage(label("size", setting()));
            else {
                int v = setting();
                String number = kind == 1 && v % 2 != 0 ? Float.toString(v / 2f) : Integer.toString(kind == 1 ? v / 2 : v);
                setMessage(label(kind == 1 ? "tracking" : "leading", (v > 0 ? "+" : "") + number));
            }
        }
    }
    protected void preview(GuiGraphicsExtractor g, int x, int y, int w, int h, float fw, float fh, int background, Runnable render) {
        float scale = Math.min((w - 6) / fw, (h - 6) / fh);
        float startX = x + (w - fw * scale) / 2, startY = y + (h - fh * scale) / 2;
        BoardPaper.proof(g, x, y, w, h);
        int l = (int)startX, t = (int)startY, r = Math.round(startX + fw * scale), b = Math.round(startY + fh * scale);
        g.fill(l - 1, t - 1, r + 1, b + 1, 0xFFB0A78E);
        g.fill(l, t, r, b, background);
        g.nextStratum();
        g.enableScissor(x, y, x + w, y + h);
        g.pose().pushMatrix();
        g.pose().translate(startX, startY);
        g.pose().scale(scale, scale);
        try {
            render.run();
            g.nextStratum();
        } finally {
            g.pose().popMatrix();
            g.disableScissor();
        }
    }
    @Override public boolean isPauseScreen() { return false; }
}
