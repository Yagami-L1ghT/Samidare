package com.l1ght.samidare.client;

import com.l1ght.samidare.shrine.ShrineItems;
import com.l1ght.samidare.shrine.ShrinePackets;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.locale.Language;
import net.minecraft.util.FormattedCharSequence;
import com.l1ght.samidare.platform.Messages;

public final class ShrineNoteScreen extends Screen {
    private final ShrinePackets.Open note;
    private String draft;
    private Component caption;
    private List<FormattedCharSequence> lines = List.of();
    private int left;
    private int top;
    private int paperWidth;
    private int bodyHeight;
    private int firstLine;
    private static final int INK = 0xFF492B1E;

    public static void open(ShrinePackets.Open note) {
        Minecraft.getInstance().setScreen(new ShrineNoteScreen(note));
    }

    private ShrineNoteScreen(ShrinePackets.Open note) {
        super(Component.translatable(switch (note.mode()) {
            case EDIT_WISH -> "screen.samidare.ema.write";
            case READ_WISH -> "screen.samidare.ema.read";
            case READ_FORTUNE -> "screen.samidare.omikuji";
        }));
        this.note = note;
        draft = note.text();
    }

    private boolean editing() { return note.mode() == ShrinePackets.Mode.EDIT_WISH; }

    @Override
    protected void init() {
        paperWidth = Math.min(272, width - 16);
        left = (width - paperWidth) / 2;
        caption = switch (note.mode()) {
            case EDIT_WISH -> Component.translatable("screen.samidare.ema.limit", ShrineItems.WISH_LIMIT);
            case READ_WISH -> Component.translatable("screen.samidare.ema.author", note.detail());
            case READ_FORTUNE -> Component.translatable("item.samidare." + note.detail());
        };
        int inner = paperWidth - 24;
        if (!editing()) {
            Component content = note.mode() == ShrinePackets.Mode.READ_FORTUNE
                    ? Component.translatable("tooltip.samidare." + note.detail()) : Component.literal(note.text());
            lines = font.split(content, inner - 8);
        }
        int footer = editing() ? 58 : 48;
        int padding = footer + 28;
        bodyHeight = Math.min(Math.max(34, height - padding - 8), editing() ? 76 : Math.max(42, lines.size() * 12 + 14));
        top = Math.max(4, (height - bodyHeight - padding) / 2);
        int buttonY = top + footer + bodyHeight;
        if (editing()) {
            var input = new MultiLineEditBox(font, left + 12, top + 40, inner, bodyHeight,
                    Component.translatable("screen.samidare.ema.placeholder"), title);
            input.setCharacterLimit(ShrineItems.WISH_LIMIT);
            input.setValue(draft);
            input.setValueListener(value -> draft = value);
            addRenderableWidget(input);
            setInitialFocus(input);
            int buttonWidth = (inner - 6) / 2;
            addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> {
                if (draft.isBlank()) return;
                Messages.sendToServer(new ShrinePackets.Write(note.token(), draft));
                onClose();
            }).bounds(left + 12, buttonY, buttonWidth, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                    .bounds(left + 18 + buttonWidth, buttonY, buttonWidth, 20).build());
        } else {
            firstLine = Math.min(firstLine, lastScroll());
            addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
                    .bounds((width - 86) / 2, buttonY, 86, 20).build());
        }
    }

    private int visibleLines() { return Math.max(1, (bodyHeight - 8) / 12); }

    private int lastScroll() { return Math.max(0, lines.size() - visibleLines()); }

    @Override
    public boolean mouseScrolled(double x, double y, double vertical) {
        if (editing() || lastScroll() == 0 || vertical == 0) return super.mouseScrolled(x, y, vertical);
        firstLine = net.minecraft.util.Mth.clamp(firstLine + (vertical < 0 ? 1 : -1), 0, lastScroll());
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        graphics.fill(0, 0, width, height, 0xA01A120F);
        int end = left + paperWidth;
        int bottom = top + bodyHeight + (editing() ? 86 : 76);
        graphics.fill(left + 3, top + 4, end + 3, bottom + 4, 0x90000000);
        graphics.fill(left, top, end, bottom, 0xFF714627);
        graphics.fill(left + 2, top + 2, end - 2, bottom - 2, 0xFFF3DCB0);
        graphics.fill(left + 3, top + 3, end - 3, top + 5, 0xFFFFE9BF);
        graphics.fill(left + 12, top + 33, end - 12, top + 34, 0xFFC29060);
        centred(graphics, title, top + 9);
        centred(graphics, caption, top + 22);
        if (!editing()) {
            int visible = Math.min(visibleLines(), lines.size() - firstLine);
            for (int row = 0; row < visible; row++)
                graphics.drawString(font, lines.get(firstLine + row), left + 14, top + 43 + row * 12, INK, false);
            if (lastScroll() > 0) {
                int start = top + 39;
                graphics.fill(end - 12, start, end - 10, start + bodyHeight, 0xFFCFA879);
                int thumb = start + firstLine * (bodyHeight - 10) / lastScroll();
                graphics.fill(end - 12, thumb, end - 10, thumb + 10, INK);
            }
        }
    }

    private void centred(GuiGraphics graphics, Component text, int y) {
        var label = font.substrByWidth(text, paperWidth - 18);
        graphics.drawString(font, Language.getInstance().getVisualOrder(label), (width - font.width(label)) / 2, y, INK, false);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
