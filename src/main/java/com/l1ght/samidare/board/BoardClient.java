package com.l1ght.samidare.board;

import com.l1ght.samidare.client.BoardEditor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class BoardClient {
    public static void open(BoardPackets.Open payload) {
        if (payload.kind() == Board.Kind.STATION) Minecraft.getInstance().setScreen(new StationEditor(payload));
        else BoardEditor.open(payload);
    }

    /** Station names have five fixed fields and their own texture composer, not a free-text canvas. */
    private static final class StationEditor extends Screen {
        private final BoardPackets.Open payload;
        private final String[] stationNames;
        private float size;

        StationEditor(BoardPackets.Open payload) {
            super(Component.translatable("screen.samidare.station"));
            this.payload = payload;
            size = payload.size();
            stationNames = StationNames.fields(payload.text(), true);
        }
        @Override protected void init() {
            int panel = Math.min(312, width - 24);
            int left = (width - panel) / 2, top = top();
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
            addRenderableWidget(new AbstractSliderButton(left, top + 125, panel, 20, sizeLabel(), (size - .3) / .7) {
                @Override protected void updateMessage() { setMessage(sizeLabel()); }
                @Override protected void applyValue() { size = .3f + .7f * (float) value; }
            });
            addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> {
                net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new BoardPackets.Edit(payload.pos(), String.join("\n", stationNames),
                        payload.color(), false, false, size, BoardStyle.DEFAULT));
                onClose();
            }).bounds(left, top + 152, panel / 2 - 4, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                    .bounds(left + panel / 2 + 4, top + 152, panel / 2 - 4, 20).build());
        }
        private Component sizeLabel() { return Component.translatable("screen.samidare.board.size", Math.round(size * 100)); }
        private int top() { return Math.max(18, (height - 190) / 2); }
        private Component stationLabel(int index) { return Component.translatable("screen.samidare.station." + StationNames.LABELS[index]); }
        @Override public boolean isPauseScreen() { return false; }
        @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            super.extractRenderState(graphics, mouseX, mouseY, partialTick);
            int top = top(), panel = Math.min(312, width - 24), left = (width - panel) / 2;
            graphics.centeredText(font, title, width / 2, top - 14, 0xFFFFFFFF);
            for (int index = 0; index < stationNames.length; index++) {
                graphics.text(font, stationLabel(index), left + (index == 4 ? panel / 2 + 4 : 0),
                        top + Math.min(index, 3) * 30, 0xFFE0E0E0);
            }
        }
    }
    private BoardClient() {}
}
