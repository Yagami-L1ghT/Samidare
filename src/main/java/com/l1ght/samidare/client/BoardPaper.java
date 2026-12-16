package com.l1ght.samidare.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/** Stationery used only by the board editors. The glyphs on the actual sign keep their own ink. */
final class BoardPaper {
    static final int INK = 0xFF363A32, PENCIL = 0xFF686151, SEAL = 0xFFAD3D2B;
    private static final int STOCK = 0xFFF7F1DB, EDGE = 0xFF493B31, RULE = 0xFFA4987D;
    private static final ResourceLocation DESK = new ResourceLocation("samidare", "textures/gui/board_desk.png");

    private static void piece(GuiGraphics g, int x, int y, int u, int v, int w, int h) {
        g.blit(DESK, x, y, u, v, w, h, 256, 352);
    }

    static void clipboard(GuiGraphics g, int l, int t, int r, int b) {
        // Walnut backing, a stack of unbleached paper and one folded steel clip.
        g.fill(l + 2, t, r - 2, b + 2, EDGE);
        g.fill(l, t + 2, r, b, EDGE);
        g.fill(l + 1, t + 1, r - 1, b, 0xFF976342);
        g.fill(l + 1, t + 1, r - 1, b - 2, 0xFFD39D62);
        g.fill(l + 3, t + 3, r - 2, b - 1, 0xFF775035);
        g.fill(l + 3, t + 2, r - 3, b - 2, 0xFFC8B994);
        g.fill(l + 3, t + 2, r - 3, b - 3, STOCK);
        g.fill(l + 3, t + 2, l + 4, b - 3, 0xFFFFFEEF);
        piece(g, (l + r) / 2 - 22, t - 7, 32, 0, 44, 12);
    }

    static void heading(GuiGraphics g, Font font, Component text, int x, int y, boolean proof) {
        if (proof) piece(g, x, y - 1, 16, 0, 13, 11);
        else piece(g, x, y - 2, 0, 0, 12, 12);
        g.drawString(font, text, x + 16, y, INK, false);
    }

    static void proof(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, RULE);
        for (int dy = 0; dy < h - 2; dy += 160) for (int dx = 0; dx < w - 2; dx += 240)
            piece(g, x + 1 + dx, y + 1 + dy, 0, 184, Math.min(240, w - 2 - dx), Math.min(160, h - 2 - dy));
    }

    private static void field(GuiGraphics g, int x, int y, int w, int h, boolean focus) {
        g.fill(x, y, x + w, y + h, focus ? SEAL : RULE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFFFFDF3);
    }

    static final class Key extends Button {
        private boolean selected;
        private int icon = -1;
        Key(int x, int y, int w, int h, Component message, OnPress action) {
            super(x, y, w, h, message, action, DEFAULT_NARRATION);
        }
        Key icon(int icon) { this.icon = icon; return this; }
        Key selected(boolean selected) { this.selected = selected; return this; }
        @Override public void renderWidget(GuiGraphics g, int mx, int my, float tick) {
            int x = getX(), y = getY(), r = x + width, b = y + height;
            boolean hot = isHoveredOrFocused(), done = icon == DONE;
            int ink = selected || done ? 0xFFFFFBE9 : INK;
            int base = selected ? (hot ? 0xFFB3422E : 0xFFC54B35) : done ? (hot ? 0xFF366259 : 0xFF446E61)
                    : (hot ? 0xFFFFE2AC : 0xFFFDF9EA);
            int edge = selected ? 0xFF822F21 : done ? 0xFF27493F : hot ? SEAL : 0xFF867961;
            g.fill(x, y, r, b, edge);
            g.fill(x + 1, y + 1, r - 1, b - 1, selected ? 0xFF963321 : done ? 0xFF2D544B : 0xFFCFC0A1);
            g.fill(x + 1, y + (selected ? 2 : 1), r - 1, b - (selected ? 1 : 3), base);
            if (hot) g.fill(x + 2, y + 2, x + 3, b - 3, ink);
            var font = Minecraft.getInstance().font;
            int tw = font.width(getMessage()), ty = y + (height - 9) / 2 + (selected ? 1 : 0);
            if (icon >= 0 && tw + 20 <= width) {
                int start = x + (width - tw - 14) / 2;
                if (done || icon == CANCEL) piece(g, start, ty, done ? 80 : 92, 0, done ? 10 : 8, 8);
                else piece(g, start, ty + 1, 104 + 12 * icon, selected ? 8 : 0, 9, 7);
                g.drawString(font, getMessage(), start + 14, ty, ink, false);
            } else if (tw <= width - 4) {
                g.drawString(font, getMessage(), x + (width - tw) / 2, ty, ink, false);
            } else renderScrollingString(g, font, 2, ink);
        }
        static final int DONE = 3, CANCEL = 4;
    }

    /* Vanilla hard-codes white, shadowed multiline text. Adapt only its drawing, not its
       input handling, selection, narration or line breaks. Keep the +1 cursor advance
       expected by both vanilla editors, without tinting the rest of the GUI. */
    private static final class Ink extends GuiGraphics {
        private boolean focus;
        Ink(GuiGraphics g) { super(Minecraft.getInstance(), g.bufferSource()); }
        Ink at(GuiGraphics g, boolean focus) {
            pose().last().pose().set(g.pose().last().pose());
            this.focus = focus;
            return this;
        }
        @Override public void blitNineSliced(ResourceLocation sprite, int x, int y, int w, int h, int border, int sw, int sh, int u, int v) {
            field(this, x, y, w, h, focus);
        }
        @Override public int drawString(Font f, String s, int x, int y, int color, boolean shadow) {
            return super.drawString(f, s, x, y, INK, false) + (shadow ? 1 : 0);
        }
        @Override public int drawString(Font f, FormattedCharSequence s, int x, int y, int color, boolean shadow) {
            return super.drawString(f, s, x, y, INK, false) + (shadow ? 1 : 0);
        }
        @Override public void fill(RenderType type, int x, int y, int r, int b, int z, int color) {
            // Vanilla draws the insert cursor as a one-pixel fill and selected text with a logic-op.
            if (type == RenderType.guiTextHighlight()) super.fill(RenderType.gui(), x, y, r, b, z, 0x66E69D40);
            else if (r == x + 1) super.fill(RenderType.gui(), x, y, r, b, z, SEAL);
            else super.fill(type, x, y, r, b, z, color);
        }
    }

    private Ink ink;
    private Ink ink(GuiGraphics g, boolean focus) {
        if (ink == null || ink.bufferSource() != g.bufferSource()) ink = new Ink(g);
        return ink.at(g, focus);
    }

    EditBox line(Font f, int x, int y, int w, Component label) {
        return new EditBox(f, x, y, w, 17, label) {
            @Override public void renderWidget(GuiGraphics g, int mx, int my, float tick) {
                super.renderWidget(ink(g, isFocused()), mx, my, tick);
            }
        };
    }

    MultiLineEditBox lines(Font f, int x, int y, int w, int h, Component label, int limit) {
        var input = new MultiLineEditBox(f, x, y, w, h, Component.empty(), label) {
            @Override protected void renderBackground(GuiGraphics g) {
                g.fill(x, y, x + w, y + h, isFocused() ? SEAL : RULE);
                piece(g, x + 1, y + 1, 0, 16 + (int)scrollAmount() % 9, w - 2, h - 2);
            }
            @Override protected void renderContents(GuiGraphics g, int mx, int my, float tick) {
                super.renderContents(ink(g, isFocused()), mx, my, tick);
            }
            @Override protected void renderDecorations(GuiGraphics g) {
                if (scrollbarVisible() && getMaxScrollAmount() > 0) {
                    int length = net.minecraft.util.Mth.clamp(h * h / (getInnerHeight() + 4), 32, h);
                    int start = y + (int)scrollAmount() * (h - length) / getMaxScrollAmount();
                    g.fill(x + w + 3, y, x + w + 5, y + h, 0xFFD5C8A8);
                    g.fill(x + w + 2, start, x + w + 6, start + length, PENCIL);
                }
                var count = Component.translatable("gui.multiLineEditBox.character_limit", getValue().length(), limit);
                g.drawString(f, count, x + w - f.width(count), y + h + 5, getValue().length() >= limit ? SEAL : PENCIL, false);
            }
        };
        input.setCharacterLimit(limit);
        return input;
    }
}
