package com.l1ght.samidare.board;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import com.l1ght.samidare.platform.Messages;

public final class SignTextClient {
    public static void open(SignTextPackets.Open payload) {
        Minecraft.getInstance().setScreen(new Editor(payload));
    }

    private static final class Editor extends Screen {
        private final SignTextPackets.Open payload;
        private String text;
        private int color;
        private boolean glowing;
        private float size;

        private Editor(SignTextPackets.Open payload) {
            super(Component.translatable("screen.samidare.sign_text"));
            this.payload = payload;
            text = payload.text();
            color = payload.color();
            glowing = payload.glowing();
            size = payload.size();
        }

        @Override
        protected void init() {
            int panel = Math.min(312, width - 24);
            int left = (width - panel) / 2;
            int top = top();
            MultiLineEditBox input = new MultiLineEditBox(font, left, top, panel, 54, Component.empty(), title);
            input.setCharacterLimit(SignTextPackets.LIMIT);
            input.setValue(text);
            input.setValueListener(value -> text = value);
            addRenderableWidget(input);
            setInitialFocus(input);
            int buttonWidth = panel / 8;
            for (int index = 0; index < Board.PALETTE.length; index++) {
                int paint = Board.PALETTE[index];
                addRenderableWidget(Button.builder(Component.literal(String.format("%06X", paint)).withStyle(style -> style.withColor(paint)),
                        button -> color = paint).bounds(left + index % 8 * buttonWidth, top + 60 + index / 8 * 21, buttonWidth, 20).build());
            }
            addRenderableWidget(Button.builder(glowLabel(), button -> {
                glowing = !glowing;
                button.setMessage(glowLabel());
            }).bounds(left, top + 106, panel / 2 - 4, 20).build());
            addRenderableWidget(new AbstractSliderButton(left + panel / 2 + 4, top + 106, panel / 2 - 4, 20, sizeLabel(), (size - .3) / .7) {
                @Override protected void updateMessage() { setMessage(sizeLabel()); }
                @Override protected void applyValue() { size = .3f + .7f * (float) value; }
            });
            addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> {
                Messages.sendToServer(new SignTextPackets.Edit(payload.pos(), text, color, glowing, size));
                onClose();
            }).bounds(left, top + 133, panel / 2 - 4, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                    .bounds(left + panel / 2 + 4, top + 133, panel / 2 - 4, 20).build());
        }

        private Component glowLabel() {
            return Component.translatable(glowing ? "screen.samidare.board.glow_on" : "screen.samidare.board.glow_off");
        }

        private Component sizeLabel() {
            return Component.translatable("screen.samidare.board.size", Math.round(size * 100));
        }

        private int top() {
            return Math.max(18, (height - 153) / 2);
        }

        @Override
        public boolean isPauseScreen() { return false; }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            super.render(graphics, mouseX, mouseY, partialTick);
            graphics.drawCenteredString(font, title, width / 2, top() - 14, 0xFF000000 | color);
        }
    }

    private SignTextClient() {}
}
