package com.l1ght.samidare.client;

import com.l1ght.samidare.board.BoardStyle;
import com.l1ght.samidare.board.MenuNorenBlock;
import com.l1ght.samidare.board.SignTextPackets;
import com.l1ght.samidare.client.BoardPaper.Key;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

final class MenuNorenEditor extends BoardFormattingScreen {
    private final SignTextPackets.Open payload;
    private final MenuNorenBlock curtain;
    private final String[] fields;
    private int previewX, step;
    MenuNorenEditor(SignTextPackets.Open data, MenuNorenBlock block) {
        super(label("menu"), data.style(), 1, 1);
        payload = data;
        curtain = block;
        fields = MenuNorenBlock.fields(data.text());
    }
    private Component name(int i) { return label(new String[]{"nameL", "priceL", "nameR", "priceR"}[i]); }
    private String text() {
        String text = String.join("\n", fields);
        return text.isBlank() ? "" : text;
    }
    @Override protected void init() {
        panel(209);
        int fieldWidth = (panel - 12) / 2;
        previewX = left + fieldWidth + 12;
        step = (bottom - top - 24) / 4;
        for (int i = 0; i < 4; i++) {
            int index = i;
            var field = paper.line(font, left, top + step*i + 12, fieldWidth, name(i));
            field.setMaxLength(MenuNorenBlock.limit(i));
            field.setValue(fields[i]);
            field.setResponder(value -> fields[index] = BoardStyle.clean(value, MenuNorenBlock.limit(index), false));
            addRenderableWidget(field);
            if (i == 0) setInitialFocus(field);
        }
        int w = Math.min(154, panel / 3 + 6), half = (panel - w - 8) / 2;
        addRenderableWidget(new Key(left, bottom - 20, half, 20, Component.translatable("gui.done"), b -> {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new SignTextPackets.Edit(payload.pos(), text(), curtain.ink, false, 1, style));
            onClose();
        }).icon(Key.DONE));
        addRenderableWidget(new Key(left + half + 4, bottom - 20, w, 20, label("font." + FONTS[style.typeface()]), b -> {
            style = style.typeface(Math.floorMod(style.typeface() + (net.minecraft.client.Minecraft.getInstance().hasShiftDown() ? -1 : 1), FONTS.length));
            b.setMessage(label("font." + FONTS[style.typeface()]));
        })).setTooltip(Tooltip.create(label("font.tip")));
        addRenderableWidget(new Key(left + panel - half, bottom - 20, half, 20, Component.translatable("gui.cancel"), b -> onClose()).icon(Key.CANCEL));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float tick) {
        super.extractRenderState(g, mx, my, tick);
        for (int i = 0; i < 4; i++) g.text(font, name(i), left, top + i*step, BoardPaper.INK, false);
        BoardPaper.heading(g, font, label("preview"), previewX, top - 14, true);
        preview(g, previewX, top, left + panel - previewX, step*4 - 4, 1, 1, 0xFF4A3829, () -> {
            g.pose().pushMatrix();
            g.pose().scale(1/64f, 1/64f);
            int fabric = curtain.indigo ? 0xFF2B3E66 : 0xFFECE5CD;
            for (int x : new int[]{1,33}) {
                g.fill(x, 8, x+30, 61, fabric);
                g.fill(x+3, 1, x+9, 8, fabric);
                g.fill(x+21, 1, x+27, 8, fabric);
            }
            g.pose().popMatrix();
            g.nextStratum();
            Draw261.gui(g,(pose,out)->draw(font,text(),style,pose,out,curtain.ink,LightCoordsUtil.FULL_BRIGHT));
        });
    }
    private static final BoardLayout.Face TITLE = new BoardLayout.Face(BoardLayout.Mode.COLUMN, .45f, .72f);
    private static final BoardLayout.Face NAME = new BoardLayout.Face(BoardLayout.Mode.COLUMN, .45f, .55f);
    private static final BoardLayout.Face PRICE = new BoardLayout.Face(BoardLayout.Mode.PRINT, .45f, .17f);
    static void draw(Font font, String text, BoardStyle style, PoseStack pose, MultiBufferSource buffers, int color, int light) {
        String[] fields = MenuNorenBlock.fields(text);
        for (int i = 0; i < 2; i++) {
            String price = fields[2*i+1];
            pose.pushPose();
            pose.translate(.025 + i*.5, .16, 0);
            BoardLayout.get(font, price.isBlank() ? TITLE : NAME, fields[2*i], 1, style).draw(pose, buffers, color, light, false);
            if (!price.isBlank()) {
                pose.translate(0, .55, 0);
                BoardLayout.get(font, PRICE, price, 1, style).draw(pose, buffers, color, light, false);
            }
            pose.popPose();
        }
    }
}
