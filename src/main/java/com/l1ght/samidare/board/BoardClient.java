package com.l1ght.samidare.board;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.network.chat.Component;
import com.l1ght.samidare.platform.Messages;

public final class BoardClient {
    public static void open(BoardPackets.Open payload) {
        Minecraft.getInstance().setScreen(new Editor(payload));
    }

    private static final class Editor extends Screen {
        private final BoardPackets.Open payload;
        private final String[] stationNames;
        private String text;
        private int color;
        private boolean background;
        private boolean glowing;
        private float size;

        private Editor(BoardPackets.Open payload) {
            super(Component.translatable(payload.kind() == Board.Kind.STATION ? "screen.samidare.station" : "screen.samidare.board"));
            this.payload = payload;
            text = payload.text();
            color = payload.color();
            background = payload.bg();
            glowing = payload.glowing();
            size = payload.size();
            stationNames = payload.kind() == Board.Kind.STATION ? StationNames.fields(text, true) : null;
        }

        @Override
        protected void init() {
            int panel = Math.min(312, width - 24);
            int left = (width - panel) / 2;
            int top = top();
            if (payload.kind() == Board.Kind.SIGN) {
                EditBox input = new EditBox(font, left, top, panel, 20, title);
                int limit = payload.w() / payload.h();
                input.setMaxLength(limit * 2);
                input.setFilter(value -> value.codePointCount(0, value.length()) <= limit);
                input.setValue(text);
                input.setResponder(value -> text = value);
                addRenderableWidget(input);
                setInitialFocus(input);
                for (int index = 0; index < Board.PALETTE.length; index++) {
                    int paint = Board.PALETTE[index];
                    int buttonWidth = panel / 8;
                    addRenderableWidget(Button.builder(Component.literal(String.format("%06X", paint)).withStyle(style -> style.withColor(paint)),
                            button -> color = paint).bounds(left + index % 8 * buttonWidth, top + 27 + index / 8 * 21, buttonWidth, 20).build());
                }
                addRenderableWidget(Button.builder(backgroundLabel(), button -> {
                    background = !background;
                    button.setMessage(backgroundLabel());
                }).bounds(left, top + 75, panel / 2 - 4, 20).build());
                addRenderableWidget(Button.builder(glowingLabel(), button -> {
                    glowing = !glowing;
                    button.setMessage(glowingLabel());
                }).bounds(left + panel / 2 + 4, top + 75, panel / 2 - 4, 20).build());
            } else if (stationNames != null) {
                for (int field = 0; field < stationNames.length; field++) {
                    int index = field;
                    int x = left + (field == 4 ? panel / 2 + 4 : 0);
                    int y = top + 10 + Math.min(field, 3) * 30;
                    EditBox input = new EditBox(font, x, y, field < 3 ? panel : panel / 2 - 4, 18, stationLabel(field));
                    input.setMaxLength(StationNames.LIMIT);
                    input.setValue(stationNames[field]);
                    input.setResponder(value -> stationNames[index] = value);
                    addRenderableWidget(input);
                    if (field == 0) setInitialFocus(input);
                }
            } else {
                MultiLineEditBox input = new MultiLineEditBox(font, left, top, panel, 94, Component.empty(), title);
                input.setCharacterLimit(512);
                input.setValue(text);
                input.setValueListener(value -> text = value);
                addRenderableWidget(input);
                setInitialFocus(input);
            }
            int controls = top + (stationNames == null ? 100 : 125);
            addRenderableWidget(new AbstractSliderButton(left, controls, panel, 20, sizeLabel(), (size - .3) / .7) {
                @Override protected void updateMessage() { setMessage(sizeLabel()); }
                @Override protected void applyValue() { size = .3f + .7f * (float) value; }
            });
            addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> {
                String content = stationNames == null ? text : String.join("\n", stationNames);
                Messages.sendToServer(new BoardPackets.Edit(payload.pos(), content, color, background, glowing, size));
                onClose();
            }).bounds(left, controls + 27, panel / 2 - 4, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                    .bounds(left + panel / 2 + 4, controls + 27, panel / 2 - 4, 20).build());
        }

        private Component backgroundLabel() {
            return Component.translatable(background ? "screen.samidare.board.background_on" : "screen.samidare.board.background_off");
        }

        private Component sizeLabel() {
            return Component.translatable("screen.samidare.board.size", Math.round(size * 100));
        }

        private Component glowingLabel() {
            return Component.translatable(glowing ? "screen.samidare.board.glow_on" : "screen.samidare.board.glow_off");
        }

        private int top() {
            return Math.max(18, (height - (stationNames == null ? 174 : 190)) / 2);
        }

        private Component stationLabel(int index) {
            return Component.translatable("screen.samidare.station." + StationNames.LABELS[index]);
        }

        @Override
        public boolean isPauseScreen() { return false; }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            super.render(graphics, mouseX, mouseY, partialTick);
            int top = top();
            graphics.drawCenteredString(font, title, width / 2, top - 14, 0xFFFFFF);
            if (stationNames == null) return;
            int panel = Math.min(312, width - 24);
            int left = (width - panel) / 2;
            for (int index = 0; index < stationNames.length; index++) {
                graphics.drawString(font, stationLabel(index), left + (index == 4 ? panel / 2 + 4 : 0),
                        top + Math.min(index, 3) * 30, 0xE0E0E0);
            }
        }
    }

    private BoardClient() {}
}
