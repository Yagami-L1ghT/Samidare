package com.l1ght.samidare.client;

import com.l1ght.samidare.board.DirectionBoardBlock.Arrow;
import com.l1ght.samidare.board.DirectionBoardBlock.Text;
import com.l1ght.samidare.board.DirectionBoardPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import com.l1ght.samidare.platform.Messages;

public final class DirectionBoardEditor extends Screen {
    private static final String KEY = "screen.samidare.direction_board";
    private static final Arrow[] PAD = {
            Arrow.FORWARD_LEFT, Arrow.FORWARD, Arrow.FORWARD_RIGHT,
            Arrow.LEFT, Arrow.NONE, Arrow.RIGHT,
            Arrow.BACK_LEFT, Arrow.BACK, Arrow.BACK_RIGHT
    };
    private final DirectionBoardPackets.Open payload;
    private final Button[] directions = new Button[PAD.length];
    private String primary;
    private String secondary;
    private String english;
    private final boolean large;
    private Arrow arrow;
    private int left;
    private int top;
    private int pad;

    private DirectionBoardEditor(DirectionBoardPackets.Open payload) {
        super(Component.translatable(KEY, payload.width(), payload.height()));
        this.payload = payload;
        large = payload.width() == 3 && payload.height() == 3;
        primary = payload.text().primary();
        secondary = payload.text().secondary();
        english = payload.text().english();
        arrow = payload.text().arrow();
    }

    public static void open(DirectionBoardPackets.Open payload) {
        Minecraft.getInstance().setScreen(new DirectionBoardEditor(payload));
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(316, width - 24);
        left = (width - panelWidth) / 2;
        int extra = large ? 37 : 0;
        top = Math.max(20, (height - 114 - extra) / 2);
        pad = left + panelWidth - 63;
        int textWidth = pad - left - 12;

        EditBox first = new EditBox(font, left, top + 13, textWidth, 20, Component.translatable(KEY + ".primary"));
        first.setMaxLength(Text.PRIMARY_LIMIT);
        first.setValue(primary);
        first.setResponder(value -> primary = value);
        addRenderableWidget(first);
        setInitialFocus(first);

        if (large) {
            EditBox second = new EditBox(font, left, top + 50, textWidth, 20, Component.translatable(KEY + ".secondary"));
            second.setMaxLength(Text.PRIMARY_LIMIT);
            second.setValue(secondary);
            second.setResponder(value -> secondary = value);
            addRenderableWidget(second);
        }
        EditBox roman = new EditBox(font, left, top + 54 + extra, textWidth, 20, Component.translatable(KEY + ".english"));
        roman.setMaxLength(Text.ENGLISH_LIMIT);
        roman.setValue(english);
        roman.setResponder(value -> english = value);
        addRenderableWidget(roman);

        for (int index = 0; index < PAD.length; index++) {
            Arrow choice = PAD[index];
            Button button = Button.builder(arrowLabel(choice), clicked -> select(choice))
                    .bounds(pad + index % 3 * 21, top + 13 + index / 3 * 21, 20, 20)
                    .tooltip(Tooltip.create(Component.translatable(KEY + "." + choice.id)))
                    .build();
            directions[index] = addRenderableWidget(button);
        }
        int half = (panelWidth - 6) / 2;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> {
            Messages.sendToServer(new DirectionBoardPackets.Edit(
                    payload.clicked(), payload.revision(), new Text(primary, secondary, english, arrow)));
            onClose();
        }).bounds(left, top + 91 + extra, half, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                .bounds(left + half + 6, top + 91 + extra, half, 20).build());
    }

    private void select(Arrow choice) {
        arrow = choice;
        for (int i = 0; i < PAD.length; i++) directions[i].setMessage(arrowLabel(PAD[i]));
    }

    private Component arrowLabel(Arrow choice) {
        String symbol = choice == Arrow.NONE ? "–" : choice.symbol;
        return Component.literal(symbol).withStyle(style -> style.withColor(choice == arrow ? 0xFFDA72 : 0xFFFFFF));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
        super.render(graphics, mouseX, mouseY, tick);
        graphics.drawCenteredString(font, title, width / 2, top - 19, 0xFFFFFF);
        graphics.drawString(font, Component.translatable(KEY + ".primary"), left, top, 0xDDDDDD);
        if (large) graphics.drawString(font, Component.translatable(KEY + ".secondary"), left, top + 37, 0xDDDDDD);
        graphics.drawString(font, Component.translatable(KEY + ".english"), left, top + (large ? 78 : 41), 0xDDDDDD);
        graphics.drawCenteredString(font, Component.translatable(KEY + ".arrow"), pad + 31, top, 0xDDDDDD);
    }

    @Override public boolean isPauseScreen() { return false; }
}
