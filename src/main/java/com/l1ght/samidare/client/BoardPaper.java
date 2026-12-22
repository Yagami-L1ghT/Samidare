package com.l1ght.samidare.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/** Stationery used only by the board editors. The glyphs on the actual sign keep their own ink. */
final class BoardPaper {
    static final int INK = 0xFF363A32, PENCIL = 0xFF686151, SEAL = 0xFFAD3D2B;
    private static final int STOCK = 0xFFF7F1DB, EDGE = 0xFF493B31, RULE = 0xFFA4987D;
    private static final Identifier DESK = Identifier.fromNamespaceAndPath("samidare", "textures/gui/board_desk.png");

    private static void piece(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, DESK, x, y, u, v, w, h, 256, 352);
    }

    static void clipboard(GuiGraphicsExtractor g, int l, int t, int r, int b) {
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

    static void heading(GuiGraphicsExtractor g, Font font, Component text, int x, int y, boolean proof) {
        if (proof) piece(g, x, y - 1, 16, 0, 13, 11);
        else piece(g, x, y - 2, 0, 0, 12, 12);
        g.text(font, text, x + 16, y, INK, false);
    }

    static void proof(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, RULE);
        for (int dy = 0; dy < h - 2; dy += 160) for (int dx = 0; dx < w - 2; dx += 240)
            piece(g, x + 1 + dx, y + 1 + dy, 0, 184, Math.min(240, w - 2 - dx), Math.min(160, h - 2 - dy));
    }

    private static void field(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focus) {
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
        @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float tick) {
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
                g.text(font, getMessage(), start + 14, ty, ink, false);
            } else if (tw <= width - 4) {
                g.text(font, getMessage(), x + (width - tw) / 2, ty, ink, false);
            } else BoardPaper.scrolling(g, font, getMessage(), x + 2, y, r - 2, b, ink);
        }
        static final int DONE = 3, CANCEL = 4;
    }

    // Preserve the real focus, mouse/IME, narration, selection and scissor paths.
    // New GUIs extract commands into a per-frame queue instead of a MultiBufferSource.
    private static final class Ink extends GuiGraphicsExtractor {
        private final GuiGraphicsExtractor parent;
        private final boolean focus, multiline;
        private boolean track = true;
        Ink(GuiGraphicsExtractor g, int mx, int my, boolean focus, boolean multiline) {
            super(Minecraft.getInstance(), ((com.l1ght.samidare.city.mixin.BoardGuiAccess) g).samidare$boardQueue(), mx, my);
            pose().set(g.pose());
            parent = g;
            this.focus = focus;
            this.multiline = multiline;
        }
        @Override public void requestCursor(com.mojang.blaze3d.platform.cursor.CursorType cursor) {
            parent.requestCursor(cursor);
        }
        @Override public void setPreeditOverlay(net.minecraft.client.gui.components.Renderable overlay) {
            parent.setPreeditOverlay(overlay);
        }
        @Override public void blitSprite(com.mojang.blaze3d.pipeline.RenderPipeline pipe, Identifier sprite, int x, int y, int w, int h) {
            if (!multiline) field(this, x, y, w, h, focus);
            else {
                // Vanilla supplies the actual scrollbar track and thumb hitboxes in this order.
                int inset = track ? 2 : 1;
                super.fill(x + inset, y, x + w - inset, y + h, track ? 0xFFD5C8A8 : PENCIL);
                track = false;
            }
        }
        @Override public void textHighlight(int x, int y, int r, int b, boolean invert) {
            super.fill(Math.min(x, r), Math.min(y, b), Math.max(x, r), Math.max(y, b), 0x66E69D40);
        }
        @Override public void fill(int x, int y, int r, int b, int color) {
            super.fill(x, y, r, b, Math.abs(r - x) == 1 ? SEAL : color);
        }
    }

    static void scrolling(GuiGraphicsExtractor g, Font f, Component value, int l, int t, int r, int b, int color) {
        int excess = f.width(value) - (r - l);
        int x = l - excess / 2;
        if (excess > 0) {
            double time = net.minecraft.util.Util.getMillis() / 1000.0;
            double period = Math.max(3, excess * .5);
            double progress = .5 - .5 * Math.cos(Math.PI * 2 * time / period);
            x = l - (int)(excess * progress);
        }
        g.enableScissor(l, t, r, b);
        try { g.text(f, value, x, t + (b - 9 - t) / 2, color, false); }
        finally { g.disableScissor(); }
    }

    EditBox line(Font f, int x, int y, int w, Component label) {
        var input = new EditBox(f, x, y, w, 17, label) {
            @Override public void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float tick) {
                super.extractWidgetRenderState(new Ink(g, mx, my, isFocused(), false), mx, my, tick);
            }
        };
        input.setTextColor(INK);
        input.setTextShadow(false);
        return input;
    }

    MultiLineEditBox lines(Font f, int x, int y, int w, int h, Component label, int limit) {
        var input = MultiLineEditBox.builder().setX(x).setY(y).setPlaceholder(Component.empty())
                .setTextColor(INK).setTextShadow(false).setCursorColor(SEAL)
                .setShowBackground(false).setShowDecorations(false).build(f, w, h, label);
        input.setCharacterLimit(limit);
        return input;
    }

    net.minecraft.client.gui.components.Renderable sheet(MultiLineEditBox input, Font f, int limit) {
        return (g, mx, my, tick) -> {
            if (!input.visible) return;
            int x = input.getX(), y = input.getY(), w = input.getWidth(), h = input.getHeight();
            g.fill(x, y, x + w, y + h, input.isFocused() ? SEAL : RULE);
            piece(g, x + 1, y + 1, 0, 16 + (int)input.scrollAmount() % 9, w - 2, h - 2);
            input.extractRenderState(new Ink(g, mx, my, input.isFocused(), true), mx, my, tick);
            int length = input.getValue().length();
            var count = Component.translatable("gui.multiLineEditBox.character_limit", length, limit);
            g.text(f, count, x + w - f.width(count), y + h + 5, length >= limit ? SEAL : PENCIL, false);
        };
    }
}
