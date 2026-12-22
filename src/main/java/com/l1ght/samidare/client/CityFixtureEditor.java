package com.l1ght.samidare.client;

import com.l1ght.samidare.city.CityFixturePackets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CityFixtureEditor extends Screen {
    private final CityFixturePackets.EditData data;
    private final List<CityFixturePackets.Field> fields;
    private final List<EditBox> inputs = new ArrayList<>();

    private CityFixtureEditor(CityFixturePackets.EditData data) {
        super(Component.translatable("block.samidare." + data.blockId()));
        this.data = data;
        fields = CityFixturePackets.fields(data.blockId());
    }

    public static void open(CityFixturePackets.EditData data) {
        if (CityFixturePackets.fields(data.blockId()).size() == data.fields().size()) {
            Minecraft.getInstance().setScreen(new CityFixtureEditor(data));
        }
    }

    private int top() {
        return Math.max(14, (height - (61 + fields.size() * 27)) / 2);
    }

    @Override
    protected void init() {
        var values = inputs.isEmpty() ? data.fields() : inputs.stream().map(EditBox::getValue).toList();
        inputs.clear();
        int left = width / 2 - 104;
        for (int i = 0; i < fields.size(); i++) {
            var field = fields.get(i);
            var label = Component.translatable("samidare.city.field." + field.key());
            var input = new EditBox(font, left + 74, top() + 27 + i * 27, 133, 19, label) {
                @Override public void insertText(String text) {
                    if(!field.numeric() || text.chars().allMatch(c -> c >= '0' && c <= '9')) super.insertText(text);
                }
            };
            input.setMaxLength(field.limit());
            input.setValue(values.get(i));
            addRenderableWidget(input);
            inputs.add(input);
        }
        int buttons = top() + 33 + fields.size() * 27;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE,
                button -> send(inputs.stream().map(EditBox::getValue).toList())).bounds(left, buttons, 66, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("samidare.city.edit.reset"),
                button -> send(List.of())).bounds(left + 71, buttons, 66, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL,
                button -> onClose()).bounds(left + 142, buttons, 66, 20).build());
        if (!inputs.isEmpty()) setInitialFocus(inputs.getFirst());
    }

    private void send(List<String> values) {
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new CityFixturePackets.Save(
                new CityFixturePackets.EditData(data.pos(), data.blockId(), data.instance(), data.revision(), values)));
        onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, top(), 0xffffff);
        for (int i = 0; i < fields.size(); i++) {
            graphics.text(font, Component.translatable("samidare.city.field." + fields.get(i).key()),
                    width / 2 - 104, top() + 33 + i * 27, 0xe2e2e2);
        }
    }

    @Override public boolean isPauseScreen() { return false; }
}
