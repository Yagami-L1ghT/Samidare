package com.l1ght.samidare.client;

import com.l1ght.samidare.board.BoardStyle;
import com.l1ght.samidare.board.DirectionBoardBlock.Arrow;
import com.l1ght.samidare.board.DirectionBoardBlock.Text;
import com.l1ght.samidare.board.DirectionBoardPackets;
import com.l1ght.samidare.client.BoardPaper.Key;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class DirectionBoardEditor extends BoardFormattingScreen {
    private static final String KEY = "screen.samidare.direction_board";
    private static final Arrow[] PAD = {
            Arrow.FORWARD_LEFT, Arrow.FORWARD, Arrow.FORWARD_RIGHT,
            Arrow.LEFT, Arrow.NONE, Arrow.RIGHT,
            Arrow.BACK_LEFT, Arrow.BACK, Arrow.BACK_RIGHT
    };
    private final DirectionBoardPackets.Open payload;
    private final Key[] directions = new Key[PAD.length];
    private final String[] fields;
    private final boolean large;
    private Arrow arrow;
    private int pad, previewX, fieldHeight;

    private DirectionBoardEditor(DirectionBoardPackets.Open payload) {
        super(Component.translatable(KEY, payload.width(), payload.height()), payload.text().style(), payload.text().size(), 1f);
        this.payload = payload;
        large = payload.height() >= 2;
        fields = new String[]{payload.text().primary(), payload.text().secondary(), payload.text().english()};
        arrow = payload.text().arrow();
    }
    public static void open(DirectionBoardPackets.Open payload) { Minecraft.getInstance().setScreen(new DirectionBoardEditor(payload)); }
    private Text text() { return new Text(fields[0].strip(), fields[1].strip(), fields[2].strip(), arrow, size, style); }
    @Override protected void init() {
        panel(large ? 192 : 167);
        int controlsY = bottom - 65;
        fieldHeight = controlsY - top - 8;
        int textWidth = (panel - 81) / 2;
        pad = left + textWidth + 7;
        previewX = pad + 70;
        for (int i = 0; i < 3; i++) {
            if (i == 1 && !large) continue;
            int index = i;
            int y = top + (i == 0 ? 0 : i == 1 ? 31 : large ? 62 : 35);
            var input = paper.line(font, left, y + 11, textWidth, fieldName(i));
            input.setMaxLength(i < 2 ? Text.PRIMARY_LIMIT : Text.ENGLISH_LIMIT);
            input.setValue(fields[i]);
            input.setResponder(value -> fields[index] = value);
            addRenderableWidget(input);
            if (i == 0) setInitialFocus(input);
        }
        for (int index = 0; index < PAD.length; index++) {
            Arrow choice = PAD[index];
            var button = new Key(pad + index % 3 * 21, top + 12 + index / 3 * 21, 20, 20,
                    Component.literal(choice == Arrow.NONE ? "–" : choice.symbol), clicked -> select(choice)).selected(choice == arrow);
            button.setTooltip(Tooltip.create(Component.translatable(KEY + "." + choice.id)));
            directions[index] = addRenderableWidget(button);
        }
        controls(controlsY, BoardStyle.LEFT, true, () -> {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new DirectionBoardPackets.Edit(payload.clicked(), payload.revision(), text()));
            onClose();
        });
    }
    private Component fieldName(int i) { return Component.translatable(KEY + (i == 0 ? ".primary" : i == 1 ? ".secondary" : ".english")); }
    private void select(Arrow choice) {
        arrow = choice;
        for (int i = 0; i < PAD.length; i++) directions[i].selected(PAD[i] == arrow);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        super.extractRenderState(g, mouseX, mouseY, tick);
        g.text(font, fieldName(0), left, top, BoardPaper.INK, false);
        if (large) g.text(font, fieldName(1), left, top + 31, BoardPaper.INK, false);
        g.text(font, fieldName(2), left, top + (large ? 62 : 35), BoardPaper.INK, false);
        var arrows = Component.translatable(KEY + ".arrow");
        g.text(font, arrows, pad + 31 - font.width(arrows) / 2, top, BoardPaper.INK, false);
        BoardPaper.heading(g, font, label("preview"), previewX, top, true);
        preview(g, previewX, top + 11, left + panel - previewX, fieldHeight - 11, payload.width(), payload.height(), 0xFF214D86,
                () -> DirectionBoardRenderer.drawPreview(font, text(), payload.width(), payload.height(), g));
    }
}
