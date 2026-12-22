package com.l1ght.samidare.client.settings;

import static com.l1ght.samidare.client.settings.CityWalk.*;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.client.terminal.TerminalClient;
import com.l1ght.samidare.client.PlacementPreview;
import com.l1ght.samidare.music.MusicPlayers;
import com.l1ght.samidare.music.MusicSettings;
import com.l1ght.samidare.terminal.TerminalPolicy;
import com.l1ght.samidare.terminal.Terminals;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.network.PacketDistributor;

/** Options shared by the Mods screen and the in-world shortcut. No client copy of world settings on disk. */
@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class SamidareConfigScreen extends Screen {
    private static final int MUTED = 0xff596478;
    private final long opened = Util.getMillis();
    private long frameAt = opened;
    private long selectedAt = opened;
    private int selected;
    private int x, top, mark, gap, rowHeight, panelWidth;
    private int viewportTop, viewportBottom;
    private float scale, rowScale, listSlope, scroll, maxScroll;
    // Logical rows are snapped for keyboard navigation. Paint and pointer hits share one interpolated offset.
    private static final int SCROLL_MS = 280;
    private float scrollFrom, shownScroll;
    private long scrollAt;
    private boolean draggingScroll;
    private double scrollGrab;
    private Setting[] rows;
    private final Screen parent;
    private TerminalPolicy.State policy;
    private boolean pending, clientEdited, musicEdited;
    private Setting lod, range, dynamic, preview, tips, music, exchange;

    public static void register(ModContainer container) {
        ClientSettings.register(container);
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new SamidareConfigScreen(parent));
    }

    @SubscribeEvent public static void commands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("samidareconfig").executes(ctx -> {
            var mc = Minecraft.getInstance();
            mc.execute(() -> { if (mc.player != null) mc.setScreen(new SamidareConfigScreen(null)); });
            return 1;
        }));
    }

    private SamidareConfigScreen(Screen parent) {
        super(t("title"));
        this.parent = parent;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("settings.samidare." + key, args);
    }

    public static void receive(TerminalPolicy.State state) {
        TerminalClient.exchangeChanged(state.enabled());
        if (Minecraft.getInstance().screen instanceof SamidareConfigScreen screen) {
            screen.policy = state;
            screen.pending = false;
            screen.refresh();
        }
    }

    private boolean connected() { return minecraft.player != null && minecraft.getConnection() != null; }

    @Override protected void init() {
        scale = Math.max(1, Math.min(width / 520f, height / 300f));
        x = Math.round(width * .05f);
        top = Math.round(height * .048f);
        int firstRow = rowHeight == 0 ? 0 : Math.round(scroll / rowHeight);
        rowHeight = Math.round(height * .082f);
        scroll = firstRow * rowHeight;
        gap = Math.round(height * .054f);
        int start = Math.round(height * .231f);
        mark = start - gap - top;
        viewportTop = start;
        // The original six rows and two group headers define the viewport, not the option count.
        viewportBottom = start + 6 * rowHeight + gap - 1;
        draggingScroll = false;
        // Follow the CITY WALK cut down the page. At narrow GUI sizes give the labels priority
        // over the angle, keeping the thumb, the row ends and their hit areas parallel.
        float right = Math.max(restingCut(width, height, viewportTop) - 13 * scale, Math.min(width * .76f, 244 * scale));
        listSlope = Math.clamp((right - 210 * scale) / scrollbarTrackHeight(), 0f, SLOPE);
        panelWidth = Math.max(1, (int) (right - listLeft(viewportTop)));
        rowScale = Math.min(scale, panelWidth / 235f);
        lod = row(start, "lod", Items.OAK_SAPLING.getDefaultInstance(), ClientSettings::toggleLod);
        range = row(start + rowHeight, "range", Items.SPYGLASS.getDefaultInstance(), ClientSettings::cycleRadius);
        dynamic = row(start + 2 * rowHeight, "dynamic", Items.CLOCK.getDefaultInstance(), ClientSettings::toggleDynamic);
        preview = row(start + 3 * rowHeight, "preview", new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                com.l1ght.samidare.tabletop.Tabletop.key("tabletop_coffee_white"))), ClientSettings::togglePreview);
        tips = row(start + 4 * rowHeight, "hints", Items.BOOK.getDefaultInstance(), ClientSettings::toggleHints);
        music = row(start + 5 * rowHeight, "music", MusicPlayers.mp3.get().getDefaultInstance(),
                () -> MusicSettings.setClientExternal(!MusicSettings.clientExternal()));
        exchange = row(start + 6 * rowHeight + gap, "exchange", Terminals.coin.get().getDefaultInstance(), this::requestChange);
        rows = new Setting[] {lod, range, dynamic, preview, tips, music, exchange};
        for (int i = 0; i < rows.length; i++) rows[i].index = i;
        layoutRows();
        shownScroll = scrollFrom = scroll;
        int buttonWidth = Math.round(76 * scale), buttonHeight = Math.round(21 * scale);
        addRenderableWidget(new Button(width - x - buttonWidth, height - top - buttonHeight, buttonWidth, buttonHeight,
                CommonComponents.GUI_DONE, b -> onClose(), narration -> narration.get()) {
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float tick) {
                boolean hot = isHoveredOrFocused();
                band(g, getX(), getY(), getWidth(), getHeight(), hot ? BLUE : WHITE);
                g.nextStratum();
                text(g, getMessage(), getX()+getWidth()/2f, getY()+getHeight()/2f, getWidth()*.76f,
                        scale*1.14f, hot ? WHITE : NAVY, true);
            }
        });
        policy = null;
        pending = false;
        refresh();
        if (connected()) net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(TerminalPolicy.Request.query());
    }

    private void requestChange() {
        if (!connected() || pending || policy == null || !policy.editable()) return;
        pending = true;
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new TerminalPolicy.Request(policy.revision(), !policy.enabled()));
    }

    private Setting row(int baseY, String id, ItemStack icon, Runnable click) {
        return addRenderableWidget(new Setting(baseY, panelWidth, rowHeight - 1, id, icon, click));
    }

    private void layoutRows() {
        if (rows == null) return;
        int contentBottom = viewportTop;
        for (Setting row : rows) contentBottom = Math.max(contentBottom, row.baseY + row.getHeight());
        maxScroll = Math.max(0, contentBottom - viewportBottom);
        scroll = Math.clamp(scroll, 0, maxScroll);
        for (Setting row : rows) {
            int y = Math.round(row.baseY - scroll);
            row.setX(Math.round(listLeft(y + row.getHeight() * .5f)));
            row.setY(y);
            // Keep offscreen controls reachable by Tab, but never activate a hidden focused row.
            if (row.isFocused() && (row.getBottom() <= viewportTop || y >= viewportBottom)) clearFocus();
        }
    }

    private float scrollPosition(long now) {
        if (scrollFrom == scroll || now - scrollAt >= SCROLL_MS) return scroll;
        float t = Math.clamp((float) (now - scrollAt) / SCROLL_MS, 0f, 1f);
        // Quick pickup, then leave a few frames for the incoming row to spring back.
        t += .46f * t * (1 - t);
        return scrollFrom + (scroll - scrollFrom) * t*t*(3 - 2*t);
    }

    private void scrollTo(float offset, boolean animate) {
        float target = Math.clamp(offset, 0, maxScroll);
        if (animate && target == scroll) return;
        long now = Util.getMillis();
        shownScroll = scrollFrom = animate ? scrollPosition(now) : target;
        scrollAt = now;
        scroll = target;
        layoutRows();
    }

    private void snap(float offset) {
        scrollTo(Math.round(offset / rowHeight) * rowHeight, true);
    }

    // One coordinate system for drawing, hit testing and keyboard navigation. The rail is
    // measured at its centre; the content has a constant gutter, not one offset per row.
    private float scrollbarX(float y) { return 6 * scale + (viewportBottom - y) * listSlope; }
    private float listLeft(float y) { return scrollbarX(y) + 10 * scale; }
    private boolean overRail(double mx, double my) {
        return my >= viewportTop && my < viewportBottom && Math.abs(mx - scrollbarX((float)my)) <= 6 * scale;
    }
    private double railPosition(double mx, double my) {
        // Project the pointer onto the track axis. Keep the grab point even if it was off-centre.
        return my + (scrollbarX((float)my) - mx) * listSlope / (1 + listSlope * listSlope);
    }
    private int scrollbarTrackHeight() { return Math.max(1, viewportBottom - viewportTop); }
    private int scrollbarThumbHeight() {
        int track = scrollbarTrackHeight();
        int content = track + Math.round(maxScroll);
        return Math.min(track, Math.max(Math.round(18 * scale), Math.round(track * track / (float) content)));
    }
    private int scrollbarThumbTop() {
        int track = scrollbarTrackHeight(), thumb = scrollbarThumbHeight();
        return viewportTop + (maxScroll <= 0 ? 0 : Math.round((track - thumb) * shownScroll / maxScroll));
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        if (!draggingScroll && deltaY != 0 && maxScroll > 0 && mouseY >= viewportTop && mouseY < viewportBottom
                && mouseX >= scrollbarX((float)mouseY) - 6*scale && mouseX <= listLeft((float)mouseY) + panelWidth + 8*scale) {
            int steps = Math.max(1, Math.round((float) Math.abs(deltaY)));
            snap(scroll - Math.copySign(steps * (float)rowHeight, (float)deltaY));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent mouse261, boolean doubleClick261) {
        double mouseX = mouse261.x(), mouseY = mouse261.y();
        int button = mouse261.button();
        if (button == 0 && maxScroll > 0 && overRail(mouseX, mouseY)) {
            int thumb = scrollbarThumbHeight(), top = scrollbarThumbTop();
            if (mouseY >= top && mouseY <= top + thumb) {
                scrollTo(shownScroll, false);
                draggingScroll = true;
                scrollGrab = railPosition(mouseX, mouseY) - top;
            } else {
                float ratio = (float) ((mouseY - viewportTop - thumb * .5) / Math.max(1, scrollbarTrackHeight() - thumb));
                snap(ratio * maxScroll);
            }
            return true;
        }
        return super.mouseClicked(mouse261, doubleClick261);
    }

    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent mouse261, double dragX, double dragY) {
        double mouseX = mouse261.x(), mouseY = mouse261.y();
        int button = mouse261.button();
        if (draggingScroll && button == 0) {
            int thumb = scrollbarThumbHeight();
            float ratio = (float) ((railPosition(mouseX, mouseY) - viewportTop - scrollGrab)
                    / Math.max(1, scrollbarTrackHeight() - thumb));
            scrollTo(ratio * maxScroll, false);
            return true;
        }
        return super.mouseDragged(mouse261, dragX, dragY);
    }

    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent mouse261) {
        double mouseX = mouse261.x(), mouseY = mouse261.y();
        int button = mouse261.button();
        if (button == 0 && draggingScroll) {
            draggingScroll = false;
            snap(scroll);
            return true;
        }
        return super.mouseReleased(mouse261);
    }

    private void refresh() {
        lod.display(ClientSettings.lod(), true);
        range.display(null, ClientSettings.lod());
        dynamic.display(ClientSettings.dynamic(), true);
        preview.display(ClientSettings.preview(), true);
        tips.display(ClientSettings.showHints(), true);
        music.display(MusicSettings.clientExternal(), true);
        exchange.display(policy == null ? null : policy.enabled(), connected() && policy != null && policy.editable() && !pending);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }

    @Override public void removed() {
        // set() applies immediately. One save per edited file prevents a watcher reload between clicks.
        if (clientEdited) ClientSettings.save();
        if (musicEdited) MusicSettings.saveClient();
        clientEdited = musicEdited = false;
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float tick) {
        long now = frameAt = Util.getMillis();
        shownScroll = scrollPosition(now);
        int next = selected;
        boolean keyboard = minecraft.getLastInputType().isKeyboard();
        for (var row : rows) {
            if (row.isFocused() && row.active && row.getBottom() > viewportTop && row.getY() < viewportBottom) next = row.index;
            if (!keyboard && row.isMouseOver(mx, my)) { next = row.index; break; }
        }
        if (!rows[next].active || rows[next].getBottom() <= viewportTop || rows[next].getY() >= viewportBottom) {
            for (var row : rows) if (row.active && row.getY() >= viewportTop && row.getBottom() <= viewportBottom) {
                next = row.index;
                break;
            }
        }
        if (next != selected) { selected = next; selectedAt = now; }
        backdrop(g, width, height, x, top, mark, selected, now - opened, now - selectedAt);
        text(g, t("header").copy().withStyle(net.minecraft.ChatFormatting.BOLD), headerX(x, mark), top + mark*.43f, x + panelWidth - headerX(x, mark), mark*.051f, INK, false);
        // Pin the local heading: the first row leaves cleanly instead of showing a half line under the logo.
        float localY = viewportTop-gap*.47f, worldY = exchange.drawY()-gap*.47f;
        text(g, t("local"), listLeft(localY)+2*rowScale, localY, panelWidth, rowScale, DEEP, false);
        g.enableScissor(0, viewportTop, width, viewportBottom);
        text(g, t("world"), listLeft(worldY)+2*rowScale, worldY, panelWidth, rowScale, DEEP, false);
        g.disableScissor();
        if (maxScroll > 0) {
            int thumbTop = scrollbarThumbTop();
            strip(g, scrollbarX(viewportTop)-scale, viewportTop, 2*scale, scrollbarTrackHeight(), listSlope, 0x36203a67);
            strip(g, scrollbarX(thumbTop)-2*scale, thumbTop, 4*scale, scrollbarThumbHeight(), listSlope,
                    draggingScroll || overRail(mx, my) ? BLUE : 0xb81747e6);
        }
        String note = !connected() ? "offline" : policy == null || pending ? "sync" : policy.saveFailed() ? "failed"
                : !policy.editable() ? "locked" : "saved";
        var status = t(note);
        float noteWidth = Math.min(width * .30f, (font.width(status)+23)*scale);
        float mid = height-top-32*scale;
        band(g, width-x-noteWidth, mid-8*scale, noteWidth, 16*scale, note.equals("failed") ? RED : 0xec0b1a4f);
        g.nextStratum();
        text(g, status, width-x-noteWidth/2, mid, noteWidth-17*scale, scale, WHITE, true);
    }

    /** Keep the localized text live (including resource-pack fonts), even at the smallest GUI size. */
    private void text(GuiGraphicsExtractor g, Component value, float left, float mid, float limit, float size, int color, boolean center) {
        int length = Math.max(1, font.width(value));
        float zoom = Math.min(size, limit / length);
        g.pose().pushMatrix();
        g.pose().translate(center ? left-length*zoom/2 : left, mid-4*zoom);
        g.pose().scale(zoom, zoom);
        g.text(font, value, 0, 0, color, false);
        g.pose().popMatrix();
    }

    private final class Setting extends Button {
        private final ItemStack icon;
        private final Component label, hint;
        private final int baseY;
        private int index;
        private Boolean checked;
        private Component value;
        Setting(int top, int w, int h, String id, ItemStack icon, Runnable action) {
            super(0, top, w, h, t(id), b -> {
                action.run();
                if (b == music) musicEdited = true;
                else if (b != exchange) clientEdited = true;
                SamidareConfigScreen.this.refresh();
            }, DEFAULT_NARRATION);
            this.baseY = top;
            this.icon = icon;
            this.label = t(id);
            this.hint = id.equals("preview") ? t("preview.hint", PlacementPreview.keyName()) : t(id + ".hint");
        }
        void display(Boolean checked, boolean enabled) {
            this.checked = checked;
            active = enabled;
            value = this == range ? t("blocks", ClientSettings.radius()) : checked == null ? Component.literal("--")
                    : t(checked ? "on" : "off");
            setMessage(label.copy().append(": ").append(value).append(". ").append(hint));
        }
        private float drawY() { return baseY - shownScroll; }
        private float entrance() { return ease(frameAt - opened - index * 32L, 180); }

        private float shift(float y, float entrance) {
            float slide = active && index == selected ? ease(frameAt - selectedAt, 140) : 0;
            return (slide * 4 - (1 - entrance) * 22) * rowScale + edgeSlide(y);
        }

        // A single reversible path: the top exits up-right, the bottom enters from below-left.
        // Drive it by edge coverage, not by events. Reversing the wheel or grabbing the thumb
        // halfway through follows the same arc, without spawning a second copy of a button.
        private float edgeSlide(float y) {
            float clipped = Math.max(0, viewportTop - y) - Math.max(0, y + getHeight() - viewportBottom);
            if (clipped == 0) return 0;
            float t = Math.min(1, Math.abs(clipped) / rowHeight);
            float windup = Math.min(1, t / .16f);
            float fly = Math.clamp((t - .16f) / .72f, 0f, 1f);
            float kick = 1.09f * fly*fly*(3 - 2*fly) - .09f * windup*windup*(3 - 2*windup);
            return Math.copySign(Math.min(getWidth()*.20f, rowHeight*2.05f), clipped) * kick;
        }

        private boolean pointerInside(double mx, double my) {
            float y = drawY();
            // Do not toggle a partially hidden row while it is passing the cursor.
            if (!active || !visible || draggingScroll || y < viewportTop || y + getHeight() > viewportBottom
                    || my < y || my >= y + getHeight() || entrance() < 1) return false;
            float left = listLeft((float)my) + shift(y, 1);
            return mx >= left && mx < left + getWidth();
        }

        @Override public boolean isMouseOver(double mx, double my) { return pointerInside(mx, my); }

        @Override public void setFocused(boolean focused) {
            super.setFocused(focused);
            if (!focused || rows == null) return;
            int start = getY() - (this == exchange ? gap : 0);
            if (start < viewportTop) snap(scroll + start - viewportTop);
            else if (getBottom() > viewportBottom) snap(scroll + getBottom() - viewportBottom);
        }

        @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float tick) {
            // AbstractWidget only knows our bounding rectangle, not the slanted clip or the motion.
            isHovered = pointerInside(mx, my);
            float y = drawY();
            float entrance = entrance();
            if (entrance <= 0 || y + getHeight() <= viewportTop || y >= viewportBottom) return;
            boolean hot = active && index == selected;
            float offset = shift(y, entrance);
            float mid = y + getHeight()/2f;
            float left = listLeft(mid) + offset;
            boolean clip = entrance < 1 || y < viewportTop || y + getHeight() > viewportBottom;
            if (clip) {
                int end = entrance < 1 ? Math.round(listLeft(y) + offset + getWidth()*entrance) : SamidareConfigScreen.this.width;
                g.enableScissor(0, viewportTop, Math.max(0, end), viewportBottom);
            }
            try {
                // As the bottom row springs in, crop the band along the rail, not a vertical edge.
                int base = !active ? 0xe5d0d6e0 : hot ? BLUE : 0xeef4f7fb;
                float trim = Math.max(0, -offset - 5*scale);
                strip(g, listLeft(y) + offset + trim, y, getWidth() - trim, getHeight(), listSlope, base);
                g.nextStratum();
                if (trim > 0) g.enableScissor((int)Math.ceil(scrollbarX(Math.max(viewportTop, y)) + 3*scale), viewportTop,
                        SamidareConfigScreen.this.width, viewportBottom);
                try {
                    drawRow(g, hot, left, left + getWidth(), mid, rowScale);
                } finally {
                    if (trim > 0) g.disableScissor();
                }
            } finally {
                if (clip) g.disableScissor();
            }
        }

        private void drawRow(GuiGraphicsExtractor g, boolean hot, float left, float right, float mid, float scale) {
            g.pose().pushMatrix();
            g.pose().translate(left + 14*scale, mid);
            g.pose().scale(scale, scale);
            g.item(icon, -8, -8);
            g.pose().popMatrix();
            float labelLeft = left + 27*scale, labelWidth = getWidth() - 91*scale;
            text(g, label, labelLeft, mid - getHeight()*.22f, labelWidth,
                    scale*1.1f, !active ? MUTED : hot ? WHITE : INK, false);
            text(g, hint, labelLeft, mid + getHeight()*.225f, labelWidth,
                    scale, !active ? MUTED : hot ? WHITE : NAVY, false);
            int ink = !active ? MUTED : hot ? WHITE : DEEP;
            if (this == range) {
                text(g, value, right-32*scale, mid, 53*scale, scale*1.1f, ink, true);
            } else {
                boolean on = Boolean.TRUE.equals(checked);
                text(g, value, right-45*scale, mid, 31*scale, scale*1.12f, ink, true);
                float track = right - 29*scale;
                band(g, track, mid-5*scale, 24*scale, 10*scale, !active ? 0xff8691a6 : hot ? NAVY : on ? BLUE : 0xff5b6684);
                band(g, track+(on?11:3)*scale, mid-3*scale, 10*scale, 6*scale, WHITE);
                g.nextStratum();
            }
        }
    }
}
