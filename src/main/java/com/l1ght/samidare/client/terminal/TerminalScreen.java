package com.l1ght.samidare.client.terminal;

import com.l1ght.samidare.client.terminal.mixin.TerminalFontAccess;
import com.l1ght.samidare.terminal.BuildExamples;
import com.l1ght.samidare.terminal.TerminalNetwork;
import com.l1ght.samidare.terminal.TerminalPrices;
import com.l1ght.samidare.terminal.Terminals;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector2f;
import org.lwjgl.glfw.GLFW;

final class TerminalScreen extends Screen {
    private enum Page { INDEX, DETAIL, EXAMPLE, WALLET, TIPS }
    private static final int[] STAR = {16, 16, 56, 511, 254, 124, 124, 198, 130};
    private Page beforeTips = Page.INDEX;
    private TerminalTips tips;

    private static final int INK = 0xff332f28, FADED = 0xff655747, VERMILION = 0xff9e3d2b, RULE = 0xffa89475;
    private static final int TAN = 0xffe4d5b7;
    private static final int[] QUANTITIES = {1, 4, 8, 16, 32, TerminalPrices.MAX_QUANTITY};
    private static final int TAB_X = 25, TAB_Y = 105, TAB_DX = 33, TAB_DY = 28, NO_TAB = -2;
    private static final int ICON_PX = 48, ICON_COLS = 10;
    private static final int SCROLL_WIDTH = 10, MIN_THUMB = 24;
    private final TerminalNetwork.Open open;
    private boolean exchangeEnabled;
    private final TerminalGraphics glass;
    private final TerminalPreview rendering = new TerminalPreview();
    private final long openedAt = System.nanoTime();
    private Page page = Page.INDEX;
    private TerminalCatalog catalog;
    private Font typeface;
    private EditBox search;
    private List<TerminalCatalog.Entry> results = List.of();
    private TerminalCatalog.Entry chosen;
    private List<Component> notes = List.of();
    private List<BuildExamples.Example> examples = List.of();
    private List<BuildExamples.Example> showing = List.of();
    private BuildExamples.Example example;
    private int category = -1, selected, first, quantity, stage = -1, balance = -1, sequence, shownExample;
    private Direction direction;
    private String key = "";
    private String hoveredKey = "";
    private int hoveredTab = NO_TAB;
    private long keyTime;
    private boolean dirty = true, pending, confirming, rotating, painted, scrollHover;
    private Component message;
    private float yaw, pitch = 23, zoom = 1;
    private Vector2f lastDrag;
    private float scrollGrab = -1;

    TerminalScreen(TerminalNetwork.Open open) {
        super(t("title"));
        this.open = open;
        exchangeEnabled = open.copper();
        this.glass = new TerminalGraphics(open.device());
        direction = open.direction();
    }

    Terminals.Device device() { return open.device(); }
    long session() { return open.session(); }
    BlockPos desk() { return open.desk(); }
    void drawDesk(Direction facing, float deskHeight, net.neoforged.neoforge.client.event.RenderLevelStageEvent event) {
        var camera=event.getLevelRenderState().cameraRenderState;
        glass.drawDesk(desk(),facing,deskHeight,camera.pos,camera.viewRotationMatrix,camera.projectionMatrix);
    }

    void exchangeChanged(boolean enabled) {
        if (exchangeEnabled == enabled) return;
        exchangeEnabled = enabled;
        if (page == Page.WALLET && !pending) {
            confirming = false;
            message = null;
        }
        dirty = true;
    }

    void guideReply(TerminalNetwork.GuideStatus status) {
        message = t(status == TerminalNetwork.GuideStatus.STOPPED ? "guide_stopped" : "receipt.closed");
        dirty = true;
    }
    private boolean phone() { return device() == Terminals.Device.PHONE; }
    private boolean laptop() { return device() == Terminals.Device.LAPTOP; }
    private int w() { return glass.width(); }
    private int h() { return glass.height(); }
    private int split() { return w() / 2; }
    private int listTop() { return phone() ? 110 : 152; }
    private int rowHeight() { return phone() ? 27 : 29; }
    private int rows() { return phone() ? 7 : Math.min(9, (h() - listTop() - 43) / rowHeight()); }
    private int trackX() { return (phone() ? w() - 21 : split() - 12) - SCROLL_WIDTH; }
    private int scrollRange() { return Math.max(0, results.size() - rows()); }
    private int qty() { return QUANTITIES[quantity]; }

    @Override protected void init() {
        setupTypeface();
        String prior = search == null ? "" : search.getValue();
        int x = phone() ? 25 : 114;
        int y = phone() ? 84 : 110;
        int space = phone() ? w() - 53 : split() - 129;
        search = new EditBox(typeface, x, y, space, 19, t("search"));
        search.setBordered(false);
        search.setTextColor(INK);
        search.setMaxLength(96);
        search.setValue(prior);
        search.setResponder(ignored -> {
            if (!search.getValue().isBlank()) category = -1;
            filter(null);
        });
        dirty = true;
    }

    private void setupTypeface() {
        var fonts = ((TerminalFontAccess) font).samidare$getFonts();
        var terminalFont = Terminals.id("terminal");
        typeface = new Font(new Font.Provider() {
            @Override public net.minecraft.client.gui.GlyphSource glyphs(net.minecraft.network.chat.FontDescription id) {
                return fonts.glyphs(id.equals(net.minecraft.network.chat.FontDescription.DEFAULT)
                        ? new net.minecraft.network.chat.FontDescription.Resource(terminalFont) : id);
            }
            @Override public net.minecraft.client.gui.font.glyphs.EffectGlyph effect() { return fonts.effect(); }
        });
    }

    void resourcesChanged() {
        if (page == Page.TIPS) page(beforeTips);
        tips = null;
        catalog = null;
        init();
    }

    private void filter(String keep) {
        if (catalog == null) return;
        results = catalog.find(search.getValue(), category);
        first = selected = 0;
        if (keep != null) {
            for (int i = 0; i < results.size(); i++) {
                var entry = results.get(i);
                if (entry.id().equals(keep) || entry.displayId().getPath().equals(keep)) {
                    selected = i;
                    first = Math.max(0, i - 2);
                    break;
                }
            }
        }
        select(selected);
    }

    private void select(int at) {
        selected = Mth.clamp(at, 0, Math.max(0, results.size() - 1));
        var previous = chosen;
        chosen = results.isEmpty() ? null : results.get(selected);
        if (previous != chosen) {
            yaw = 0;
            pitch = 23;
            zoom = 1;
        }
        if (selected < first) first = selected;
        if (selected >= first + rows()) first = selected - rows() + 1;
        first = Math.min(first, scrollRange());
        notes = chosen == null ? List.of() : chosen.stack().getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL)
                .stream().skip(1).filter(line -> !line.getString().isBlank()).toList();
        examples = chosen == null || chosen.blockId() == null ? List.of() : BuildExamples.forBlock(chosen.blockId());
        confirming = false;
        message = null;
        dirty = true;
    }

    private void category(int index) {
        category = index;
        search.setValue("");
        search.setFocused(false);
        filter(null);
    }

    private void page(Page next) {
        page = next;
        search.setFocused(false);
        confirming = false;
        message = null;
        rotating = false;
        lastDrag = null;
        scrollGrab = -1;
        scrollHover = false;
        hoveredTab = NO_TAB;
        zoom = 1;
        boolean item = next == Page.INDEX || next == Page.DETAIL;
        yaw = item ? 0 : -36;
        pitch = item ? 23 : 31;
        dirty = true;
    }

    @Override public void tick() {
        super.tick();
        if (minecraft.player == null || minecraft.level == null) { onClose(); return; }
        if (laptop()) {
            if (!minecraft.level.getBlockState(open.desk()).is(Terminals.laptop.get())
                    || minecraft.player.getEyePosition().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(open.desk())) > 36) {
                onClose();
                return;
            }
        } else if (!(minecraft.player.getItemInHand(open.hand()).getItem() instanceof Terminals.Handheld held)
                || held.device != device()) { onClose(); return; }
        if (painted && catalog == null && (page == Page.INDEX || page == Page.DETAIL)) {
            catalog = TerminalCatalog.get(minecraft);
            filter(chosen == null ? open.selected() : chosen.id());
        }
        int current = Terminals.balance(minecraft.player);
        if (balance != current) {
            balance = current;
            dirty = true;
        }
        if (search.isFocused() && minecraft.level.getGameTime() % 5 == 0) dirty = true;
        if (page == Page.EXAMPLE && activeExample() && minecraft.level.getGameTime() % 5 == 0) dirty = true;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float ticks) {
        if (!laptop()) glass.pose(width, height, openedAt);
        String hovered = glass.keyAt(mouseX, mouseY);
        if (phone() && !hoveredKey.equals(hovered)) {
            hoveredKey = hovered;
            dirty = true;
        }
        if (catalog != null && page == Page.INDEX) {
            var point = glass.pointer(mouseX, mouseY);
            int tab = point == null || phone() ? NO_TAB : tabAt(point.x, point.y);
            if (tab != hoveredTab) {
                hoveredTab = tab;
                dirty = true;
            }
            boolean overTrack = point != null && onTrack(point.x, point.y);
            if (scrollHover != overTrack) {
                scrollHover = overTrack;
                dirty = true;
            }
        }
        if (dirty) {
            gui.nextStratum();
            glass.paint(this::paint);
            dirty = false;
            painted = true;
        }
        if (laptop()) return;
        boolean pressed = System.nanoTime() - keyTime < 125_000_000;
        glass.draw(gui, open.hand(), pressed ? key : hovered, pressed);
    }

    private void paint(GuiGraphicsExtractor gui) {
        var skin = Terminals.id("textures/gui/terminal/" + (phone() ? "pocket" : "folio") + ".png");
        int textureW = phone() ? 360 : 768, textureH = phone() ? 360 : 480;
        gui.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, skin, 0, 0, w(), h(), 0, 0, textureW, textureH, textureW, textureH);
        boolean hasTips = page == Page.TIPS || page == Page.INDEX || page == Page.DETAIL;
        text(gui, t(page == Page.TIPS ? "tips.interest" : phone() ? "pocket_title" : "title"),
                23, 20, phone() && page == Page.TIPS ? 1.8f : phone() ? 2 : 2.2f, INK, hasTips ? starX() - 30 : w() - 165);
        if (hasTips) star(gui);
        gui.item(new ItemStack(Terminals.coin.get()), w() - 86, 25);
        text(gui, Component.literal(Integer.toString(Math.max(0, balance))), w() - 65, 25, 1.65f, VERMILION, 53);
        rule(gui, 20, 48, w() - 20);
        if (!phone()) nav(gui);
        switch (page) {
            case INDEX -> index(gui);
            case DETAIL -> phoneDetail(gui);
            case EXAMPLE -> example(gui);
            case TIPS -> discovery(gui);
            case WALLET -> wallet(gui);
        }
        rule(gui, 20, h() - 39, w() - 20);
        boolean hint = phone() ? !hoveredKey.isEmpty() : page == Page.INDEX && hoveredTab != NO_TAB;
        text(gui, message == null || hint ? footer() : message, 23, h() - 28, phone() ? 1.18f : 1.32f,
                message == null && !hint ? FADED : VERMILION, w() - 46);
    }

    private int starX() { return w() - (phone() ? 157 : 195); }

    private void star(GuiGraphicsExtractor gui) {
        int left = starX(), color = page == Page.TIPS ? INK : VERMILION;
        // Draw the same little bookmark on every device, independent of symbol font coverage.
        for (int y = 0; y < STAR.length; y++) {
            int line = STAR[y];
            for (int x = 0; x < 9; x++) if ((line & (1 << x)) != 0)
                gui.fill(left + 2*x, 21 + 2*y, left + 2*x + 2, 23 + 2*y, color);
        }
        text(gui, t(page == Page.TIPS ? "tips.back" : "tips.star"), left + 23, 23,
                phone() ? 1.34f : 1.65f, color, w() - left - 115);
    }

    private void toggleTips() {
        if (page == Page.TIPS) {
            page(beforeTips);
            return;
        }
        if (catalog == null || page != Page.INDEX && page != Page.DETAIL) return;
        boolean initial = tips == null;
        if (initial) tips = TerminalTips.load(catalog);
        if (tips.topics.isEmpty()) { message = t("tips.empty"); dirty = true; return; }
        if (initial) tips.focus("pairs.satchel", null);
        if (chosen != null && (page == Page.DETAIL || !phone() || !search.getValue().isBlank()))
            tips.focus(null, chosen.id());
        beforeTips = page;
        page(Page.TIPS);
    }

    private int tipLeft() { return phone() ? 23 : 224; }
    private int topicRows() { return Math.min(tips.topics.size(), (h() - 181) / 26); }
    private int topicStart() { return Mth.clamp(tips.group - topicRows()/2, 0, tips.topics.size() - topicRows()); }
    private int tipBar() { return h() - 71; }
    private int tipIcons() { return tipBar() - 39; }

    private void discovery(GuiGraphicsExtractor gui) {
        int x = tipLeft(), width = w() - x - 23;
        int y = phone() ? 59 : 106;
        if (!phone()) {
            text(gui, t("tips.topic"), 25, y, 1.55f, FADED, 114);
            text(gui, Component.literal((tips.group + 1) + " / " + tips.topics.size()), 144, y, 1.32f, FADED, 69);
            for (int i = 0; i < topicRows(); i++) {
                int at = 133 + i * 26, index = topicStart() + i;
                boolean selected = index == tips.group;
                if (selected) {
                    gui.fill(23, at, 202, at + 25, TAN);
                    gui.fill(24, at + 2, 26, at + 23, VERMILION);
                }
                text(gui, Component.literal(tips.topics.get(index).title()), 33, at + 6, 1.4f,
                        selected ? VERMILION : INK, 165);
            }
            text(gui, t("tips.intro"), x, y, 1.42f, FADED, width);
            y += 30;
        }
        var topic = tips.topic();
        var card = tips.card();
        text(gui, Component.literal("<  " + topic.title() + "  >"), x, y, 1.45f, VERMILION, width - 65);
        text(gui, Component.literal((tips.row + 1) + " / " + topic.cards().size()), w() - 78, y, 1.28f, FADED, 58);
        rule(gui, x, y + 22, w() - 23);
        text(gui, Component.literal(card.title()), x, y + 34, phone() ? 1.88f : 2.2f, INK, width);
        int start = y + (phone() ? 66 : 74);
        float scale = phone() ? 1.58f : 1.78f;
        var body = Component.literal(card.body());
        var lines = typeface.split(body, (int)(width / scale));
        while (scale > 1.08f && lines.size() * (int)(13 * scale) > tipIcons() - start - 8) {
            scale -= .08f;
            lines = typeface.split(body, (int)(width / scale));
        }
        for (var line : lines) {
            drawLine(gui, line, x, start, scale, INK);
            start += (int)(13 * scale);
        }
        for (int i = 0; i < card.items().size(); i++) {
            int left = x + i * 30;
            gui.fill(left, tipIcons(), left + 25, tipIcons() + 25, TAN);
            gui.item(card.items().get(i).stack(), left + 4, tipIcons() + 4);
        }
        int label = x + card.items().size() * 30 + 4;
        text(gui, card.items().get(0).title(), label, tipIcons() + 6, 1.3f, FADED, w() - label - 22);
        int unit = width / 4;
        command(gui, t("tips.previous"), x, tipBar(), unit - 8, INK);
        command(gui, t("tips.next"), x + unit, tipBar(), unit - 8, INK);
        command(gui, t("tips.view"), x + 2 * unit, tipBar(), unit - 8, VERMILION);
        command(gui, t("tips.back"), x + 3 * unit, tipBar(), unit, INK);
    }

    private void showTipItem(int index) {
        var item = tips.card().items().get(index);
        // Navigate through the normal catalogue; no order is submitted by opening a card.
        page(phone() ? Page.DETAIL : Page.INDEX);
        category = -1;
        search.setValue(item.itemId().toString());
        filter(item.id());
    }

    private void clickTip(float x, float y) {
        int left = tipLeft(), width = w() - left - 23;
        if (!phone() && x >= 23 && x < 202 && y >= 133 && y < 133 + 26 * topicRows()) {
            tips.topic(topicStart() + ((int)y - 133) / 26);
        } else if (x >= left && x < w() - 23) {
            int offset = (int)x - left, top = phone() ? 59 : 136;
            if (y >= top - 4 && y < top + 23) tips.topic(tips.group + (offset < 26 ? -1 : 1));
            else if (y >= tipIcons() && y < tipIcons() + 25 && offset % 30 < 25 && offset / 30 < tips.card().items().size())
                showTipItem(offset / 30);
            else if (y >= tipBar() - 3 && y < tipBar() + 23) {
                switch (offset / (width / 4)) {
                    case 0 -> tips.advance(-1);
                    case 1 -> tips.advance(1);
                    case 2 -> showTipItem(0);
                    case 3 -> toggleTips();
                }
            }
        }
        dirty = true;
    }

    private void nav(GuiGraphicsExtractor gui) {
        text(gui, t("index"), 23, 64, 1.65f, page == Page.INDEX ? VERMILION : INK, 100);
        if (page == Page.EXAMPLE || TerminalClient.guide != null) {
            text(gui, t(page == Page.EXAMPLE ? "examples" : "resume"), 137, 64, 1.65f,
                    page == Page.EXAMPLE ? VERMILION : INK, 144);
        }
        text(gui, t("wallet"), w() - 125, 64, 1.65f, page == Page.WALLET ? VERMILION : INK, 108);
        rule(gui, 20, 89, w() - 20);
    }

    private void index(GuiGraphicsExtractor gui) {
        if (catalog == null) {
            text(gui, t("catalog_loading"), 25, phone() ? 85 : 113, 1.4f, FADED, w() - 50);
            return;
        }
        var tab = categoryTitle(category);
        if (phone()) {
            tabIcon(gui, category, 22, 52);
            text(gui, tab, 51, 61, 1.4f, FADED, w() - 75);
            drawSearch(gui, 24, 81, w() - 24);
            list(gui, 21);
            return;
        }
        drawSearch(gui, 108, 104, split() - 12);
        text(gui, tab, 111, 132, 1.18f, FADED, split() - 125);
        for (int i = -1; i < catalog.categories.size(); i++) {
            int cell = i + 1;
            int x = TAB_X + cell % 2 * TAB_DX, y = TAB_Y + cell / 2 * TAB_DY;
            if (i == category) {
                gui.fill(x - 3, y + 2, x - 1, y + 23, VERMILION);
                gui.fill(x, y, x + 27, y + 25, TAN);
            } else if (i == hoveredTab) gui.fill(x, y, x + 27, y + 25, 0xffebdebf);
            tabIcon(gui, i, x + 2, y + 1);
        }
        list(gui, 106);
        if (chosen == null) {
            text(gui, t("no_results"), split() + 19, 142, 1.6f, FADED, split() - 42);
            return;
        }
        details(gui);
    }

    private void tabIcon(GuiGraphicsExtractor gui, int category, int x, int y) {
        int icon = category < 0 ? TerminalCatalog.ALL_ICON : catalog.categories.get(category).icon();
        gui.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, Terminals.id("textures/gui/terminal/index_ink.png"), x, y, 24, 24,
                icon % ICON_COLS * ICON_PX, icon / ICON_COLS * ICON_PX, ICON_PX, ICON_PX, ICON_COLS * ICON_PX, 2 * ICON_PX);
    }

    private Component categoryTitle(int tab) {
        return tab < 0 ? t("all") : catalog.categories.get(tab).title();
    }

    private int tabAt(float x, float y) {
        if (x < TAB_X - 3 || x >= TAB_X + 2 * TAB_DX || y < TAB_Y) return NO_TAB;
        int index = (int)(y - TAB_Y) / TAB_DY * 2 + (x >= TAB_X + TAB_DX ? 1 : 0) - 1;
        return index < catalog.categories.size() ? index : NO_TAB;
    }

    private void drawSearch(GuiGraphicsExtractor gui, int x, int y, int end) {
        rule(gui, x, y + 21, end);
        if (search.getValue().isEmpty() && !search.isFocused()) text(gui, t("search"), x + 5, y + 7, 1.2f, FADED, end - x - 5);
        search.extractRenderState(gui, -1, -1, 0);
    }

    private void list(GuiGraphicsExtractor gui, int x) {
        int y = listTop(), step = rowHeight(), end = trackX() - 5;
        for (int row = 0; row < rows() && row + first < results.size(); row++) {
            var entry = results.get(row + first);
            int at = y + row * step;
            if (row + first == selected) {
                gui.fill(x, at, end, at + step - 1, TAN);
                gui.fill(x, at + 2, x + 3, at + step - 3, VERMILION);
            }
            gui.item(entry.stack(), x + 8, at + 4);
            text(gui, entry.title(), x + 30, at + 7, phone() ? 1.52f : 1.45f, INK, end - x - 36);
            gui.fill(x + 6, at + step - 1, end, at + step, 0xffcfbc98);
        }
        if (scrollRange() > 0) {
            int bar = trackX(), top = thumbTop(), thumb = thumbHeight();
            gui.fill(bar, y, bar + SCROLL_WIDTH, y + step * rows(), 0xffd7c6a7);
            gui.fill(bar + 1, y + 1, bar + SCROLL_WIDTH - 1, y + step * rows() - 1, 0xffe6d9c0);
            gui.fill(bar, top, bar + SCROLL_WIDTH, top + thumb, scrollHover || scrollGrab >= 0 ? 0xff833b2e : VERMILION);
            for (int i = -2; i <= 2; i += 2) gui.horizontalLine(bar + 3, bar + SCROLL_WIDTH - 4, top + thumb / 2 + i, 0xffedc8a3);
        }
    }

    private int thumbHeight() { return Math.max(MIN_THUMB, Math.round(rowHeight() * rows() * (float)rows() / results.size())); }

    private int thumbTop() {
        return listTop() + Math.round(first / (float)scrollRange() * (rowHeight() * rows() - thumbHeight()));
    }

    private boolean onTrack(float x, float y) {
        int bar = trackX();
        return scrollRange() > 0 && x >= bar - 3 && x < bar + SCROLL_WIDTH + 4
                && y >= listTop() && y < listTop() + rowHeight() * rows();
    }

    private void scrollTo(float y) {
        if (scrollRange() == 0) return;
        int travel = rowHeight() * rows() - thumbHeight();
        first = Mth.clamp(Math.round((y - listTop() - scrollGrab) * scrollRange() / travel), 0, scrollRange());
        dirty = true;
    }

    private void phoneDetail(GuiGraphicsExtractor gui) {
        if (chosen != null) details(gui);
    }

    private void details(GuiGraphicsExtractor gui) {
        var a = viewport();
        diagram(gui, a);
        rendering.item(gui, a, h(), chosen.stack(), yaw, pitch, zoom);
        int x = a.x();
        int y = a.y() + a.height();
        int orderY = h() - (phone() ? 65 : 67);
        text(gui, chosen.title(), x, y + 10, 1.65f, INK, a.width());
        text(gui, t("source_tab", categoryTitle(chosen.category())), x, y + 33, 1.25f, FADED, a.width());
        var idLabel = t(chosen.blockId() == null ? "item_id" : "block_id");
        int next = drawId(gui, idLabel, chosen.displayId().toString(), x, y + 52, a.width());
        int noteEnd = examples.isEmpty() ? orderY : exampleLinkY();
        notes(gui, x, next + 5, a.width(), Math.min(3, Math.max(0, (noteEnd - next - 7) / 15)));
        if (!examples.isEmpty()) {
            var label = examples.size() == 1 ? t("example_link", examples.getFirst().name()) : t("example_count", examples.size());
            command(gui, label, x, exampleLinkY(), a.width(), VERMILION);
        }
        orderLine(gui, x, orderY);
    }

    private int exampleLinkY() { return h() - 96; }

    private int drawId(GuiGraphicsExtractor gui, Component label, String id, int x, int y, int span) {
        int left = (int)Math.ceil(typeface.width(label) * 1.05) + 8;
        text(gui, label, x, y, 1.05f, FADED, left);
        float scale = 1.15f;
        var lines = typeface.split(Component.literal(id), Math.max(1, (int)((span - left) / scale)));
        for (var line : lines) {
            drawLine(gui, line, x + left, y, scale, INK);
            y += 14;
        }
        return y;
    }

    private void notes(GuiGraphicsExtractor gui, int x, int y, int span, int count) {
        float scale = phone() ? 1.45f : 1.35f;
        int line = 0;
        for (Component note : notes) {
            for (var fragment : typeface.split(Component.literal(note.getString()), (int)(span / scale))) {
                if (line == count) return;
                drawLine(gui, fragment, x, y + 15 * line++, scale, FADED);
            }
        }
    }

    private void orderLine(GuiGraphicsExtractor gui, int x, int y) {
        int price = chosen == null ? 0 : TerminalPrices.cost(chosen.id(), qty());
        if (price == 0) {
            text(gui, t("archive"), x, y, 1.45f, FADED, w() - x - 20);
            return;
        }
        text(gui, t("quantity", qty()), x, y, 1.45f, INK, 104);
        text(gui, t(confirming ? "confirm" : "buy", price), x + 111, y, 1.45f, VERMILION, w() - x - 130);
    }

    private void wallet(GuiGraphicsExtractor gui) {
        int y = phone() ? 90 : 124;
        text(gui, t("coin_name"), 28, y - 20, 2.2f, INK, w() - 55);
        gui.item(new ItemStack(Items.COPPER_INGOT), 30, y + 33);
        text(gui, Component.literal("1   →   16"), 59, y + 30, 2.35f, VERMILION, 200);
        gui.item(new ItemStack(Terminals.coin.get()), 180, y + 33);
        text(gui, t(exchangeEnabled ? "copper_on" : "copper_off"), 28, y + 85, 1.4f, FADED, w() - 56);
        if (exchangeEnabled) {
            text(gui, t("quantity", qty()), 28, y + 133, 1.5f, INK, 110);
            text(gui, t(confirming ? "mint_confirm" : "mint", qty() * 16), 146, y + 133, 1.5f, VERMILION, w() - 166);
        }
    }

    private void example(GuiGraphicsExtractor gui) {
        var a = viewport();
        int right = w() - 23;
        text(gui, example.name(), 23, phone() ? 61 : 103, phone() ? 1.47f : 1.68f, INK,
                w() - (showing.size() == 1 ? 46 : 127));
        if (showing.size() > 1) {
            command(gui, Component.literal((shownExample + 1) + "/" + showing.size() + "  →"), right - 65, phone() ? 56 : 97, 65, VERMILION);
        }
        diagram(gui, a);
        rendering.example(gui, a, h(), example, stage, direction, yaw, pitch, zoom);
        int y = a.y() + a.height() + 9;
        var bounds = example.bounds(direction);
        Component note = stage >= 0 ? example.steps().get(stage).hint(direction)
                : t("footprint", (int)bounds.getXsize(), (int)bounds.getZsize(), (int)bounds.getYsize());
        float size = phone() ? 1.22f : 1.45f;
        var lines = typeface.split(note, (int)((w() - 46) / size));
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            drawLine(gui, lines.get(i), 23, y + i * 16, size, INK);
        }
        int stepsY = h() - 103, startY = h() - 68;
        command(gui, t("assembled"), 23, stepsY, 79, stage < 0 ? VERMILION : INK);
        command(gui, Component.literal("←"), 111, stepsY, 23, stage < 0 ? FADED : INK);
        text(gui, Component.literal((stage < 0 ? "·" : stage + 1) + " / " + example.steps().size()), 139, stepsY + 3, 1.35f, INK, 61);
        command(gui, Component.literal("→"), 202, stepsY, 24, stage == example.steps().size() - 1 ? FADED : INK);
        if (stage >= 0) command(gui, t("parts"), 240, stepsY, 96, INK);
        boolean active = activeExample();
        if (active && !phone()) {
            var guide = TerminalClient.guide;
            text(gui, t("site", guide.origin().toShortString()), 352, stepsY + 3, 1.24f, FADED, w() - 374);
        }
        command(gui, t("orientation", cardinal(direction)), 23, startY, phone() ? 107 : 144, INK);
        if (active) command(gui, t("stop"), phone() ? 137 : w() - 308, startY, phone() ? 83 : 121, FADED);
        command(gui, t(active ? "reselect_origin" : "choose_origin"), right - (phone() ? 110 : 150),
                startY, phone() ? 110 : 150, VERMILION);
    }

    private void command(GuiGraphicsExtractor gui, Component label, int x, int y, int width, int color) {
        text(gui, label, x + 2, y + 3, phone() ? 1.32f : 1.45f, color, width - 4);
        rule(gui, x, y + 19, x + width);
    }

    private boolean activeExample() {
        var guide = TerminalClient.guide;
        return guide != null && guide.example() == example;
    }

    private TerminalPreview.Area viewport() {
        return switch (page) {
            case INDEX -> new TerminalPreview.Area(split() + 16, 105, split() - 37, h() - 318);
            case DETAIL -> new TerminalPreview.Area(23, 58, w() - 46, 88);
            case EXAMPLE -> new TerminalPreview.Area(23, phone() ? 82 : 126, w() - 46, h() - (phone() ? 235 : 273));
            case WALLET, TIPS -> new TerminalPreview.Area(0, 0, 0, 0);
        };
    }

    private void diagram(GuiGraphicsExtractor gui, TerminalPreview.Area a) {
        gui.fill(a.x(), a.y(), a.x() + a.width(), a.y() + a.height(), 0xffe9ddc5);
        for (int x = a.x() + 11; x < a.x() + a.width(); x += 16)
            gui.verticalLine(x, a.y(), a.y() + a.height() - 1, 0xffdbceb4);
        for (int y = a.y() + 11; y < a.y() + a.height(); y += 16)
            gui.horizontalLine(a.x(), a.x() + a.width() - 1, y, 0xffdbceb4);
        rule(gui, a.x(), a.y(), a.x() + a.width());
        rule(gui, a.x(), a.y() + a.height(), a.x() + a.width());
    }

    private void text(GuiGraphicsExtractor gui, Component text, int x, int y, float scale, int color, int span) {
        int available = Math.max(1, (int)(span / scale));
        String label = text.getString();
        if (typeface.width(label) > available) label = typeface.plainSubstrByWidth(label, Math.max(0, available - typeface.width("…"))) + "…";
        drawLine(gui, Component.literal(label).getVisualOrderText(), x, y, scale, color);
    }

    private void drawLine(GuiGraphicsExtractor gui, net.minecraft.util.FormattedCharSequence text, int x, int y, float scale, int color) {
        gui.pose().pushMatrix();
        gui.pose().translate(x, y);
        gui.pose().scale(scale, scale);
        gui.text(typeface, text, 0, 0, color, false);
        gui.pose().popMatrix();
    }

    private static void rule(GuiGraphicsExtractor gui, int x, int y, int end) {
        gui.horizontalLine(x, end, y, RULE);
    }

    private Component footer() {
        if (page == Page.INDEX && hoveredTab != NO_TAB) return categoryTitle(hoveredTab);
        if (page != Page.TIPS && phone() && !hoveredKey.isEmpty()) {
            String gesture = switch (hoveredKey) {
                case "up" -> page == Page.EXAMPLE ? "example_next" : page == Page.DETAIL ? "tilt" : "select";
                case "down" -> page == Page.EXAMPLE ? "direction" : page == Page.DETAIL ? "tilt" : "select";
                case "left", "right" -> page == Page.EXAMPLE ? "steps" : page == Page.DETAIL ? "rotate" : "category";
                case "accept" -> page == Page.EXAMPLE ? "site" : page == Page.INDEX ? "read" : "accept";
                case "tabs" -> page == Page.DETAIL && !examples.isEmpty() ? "examples" : "tabs";
                default -> hoveredKey;
            };
            return t("key." + gesture);
        }
        return switch (page) {
            case INDEX -> phone() ? t("phone_list") : t("listing", results.size());
            case DETAIL -> t(examples.isEmpty() ? "phone_detail" : "phone_example");
            case EXAMPLE -> t(phone() ? "example_phone_hint" : "example_hint");
            case TIPS -> t("tips.hint");
            case WALLET -> t("wallet_hint");
        };
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent mouse261, boolean doubleClick261) {
        double mx = mouse261.x(), my = mouse261.y();
        int button = mouse261.button();
        if (button != 0) return false;
        String physical = glass.keyAt(mx, my);
        if (!physical.isEmpty()) {
            press(physical);
            return true;
        }
        var point = glass.pointer(mx, my);
        if (point == null) return false;
        float x = point.x, y = point.y;
        if (y >= 14 && y <= 45 && x >= starX() - 4 && x < w() - 91
                && (page == Page.TIPS || page == Page.INDEX || page == Page.DETAIL)) {
            toggleTips();
            return true;
        }
        if (!phone() && y >= 55 && y <= 86) {
            if (x < 129) page(Page.INDEX);
            else if (x < 280 && TerminalClient.guide != null) resumeExample();
            else if (x >= w() - 138) page(Page.WALLET);
            else return false;
            return true;
        }
        switch (page) {
            case INDEX -> {
                if (catalog == null) return false;
                if (onTrack(x, y)) {
                    search.setFocused(false);
                    int top = thumbTop(), thumb = thumbHeight();
                    scrollGrab = y >= top && y < top + thumb ? y - top : thumb * .5f;
                    scrollTo(y);
                    return true;
                }
                if (phone()) return false;
                if (y >= 104 && y < 126 && x >= 107 && x < split()) {
                    search.setFocused(true);
                    search.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, y, mouse261.buttonInfo()), doubleClick261);
                } else {
                    search.setFocused(false);
                    int tab = tabAt(x, y);
                    if (tab != NO_TAB) category(tab);
                    else if (x >= 106 && x < trackX() - 5 && y >= listTop() && y < listTop() + rows() * rowHeight()) {
                        int row = first + (int)(y - listTop()) / rowHeight();
                        if (row < results.size()) select(row);
                    }
                    else if (onExampleLink(x, y)) openExample();
                    else if (x >= split() + 15 && y >= h() - 72 && y < h() - 46) {
                        if (x < split() + 125) amount(1);
                        else action(false);
                    }
                }
            }
            case DETAIL -> {
                if (onExampleLink(x, y)) openExample();
            }
            case TIPS -> { clickTip(x, y); return true; }
            case EXAMPLE -> exampleControl(x, y);
            case WALLET -> {
                if (phone()) return false;
                if (y >= 244 && y < 279 && exchangeEnabled) {
                    if (x < 136) amount(1);
                    else action(true);
                }
            }
        }
        if (viewport().contains(x, y)) {
            rotating = true;
            lastDrag = point;
        }
        dirty = true;
        return true;
    }

    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent mouse261, double dx, double dy) {
        double mx = mouse261.x(), my = mouse261.y();
        int button = mouse261.button();
        if (scrollGrab >= 0 && button == 0) {
            var point = glass.pointer(mx, my, false);
            if (point != null) scrollTo(point.y);
            return true;
        }
        if (!rotating || button != 0) return false;
        var point = glass.pointer(mx, my);
        if (point == null) { lastDrag = null; return true; }
        if (lastDrag != null) {
            float moveX = point.x - lastDrag.x;
            float moveY = point.y - lastDrag.y;
            yaw += moveX * .55f;
            pitch = Mth.clamp(pitch + moveY * .45f, -10, 78);
            dirty = true;
        }
        lastDrag = point;
        return true;
    }

    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent mouse261) {
        double x = mouse261.x(), y = mouse261.y();
        int button = mouse261.button();
        if (button != 0) return false;
        boolean handled = rotating || scrollGrab >= 0;
        scrollGrab = -1;
        rotating = false;
        lastDrag = null;
        if (handled) dirty = true;
        return handled;
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        var point = glass.pointer(x, y);
        if (point == null || vertical == 0) return false;
        if (page == Page.TIPS) {
            int step = vertical > 0 ? -1 : 1;
            if (!phone() && point.x < tipLeft()) tips.topic(tips.group + step);
            else tips.advance(step);
        } else if (page == Page.INDEX && (phone() || point.x < split())) {
            first = Mth.clamp(first - (vertical > 0 ? 2 : -2), 0, scrollRange());
        } else if (viewport().contains(point.x, point.y)) {
            zoom = Mth.clamp(zoom * (vertical > 0 ? 1.12f : .89f), .5f, 3);
        }
        dirty = true;
        return true;
    }

    private boolean onExampleLink(float x, float y) {
        return !examples.isEmpty() && x >= viewport().x() && x <= viewport().x() + viewport().width()
                && y >= exampleLinkY() - 2 && y < exampleLinkY() + 22;
    }

    private void openExample() {
        if (examples.isEmpty()) return;
        showing = examples;
        shownExample = 0;
        example = showing.getFirst();
        direction = open.direction();
        stage = -1;
        page(Page.EXAMPLE);
    }

    private void resumeExample() {
        var guide = TerminalClient.guide;
        if (guide == null) return;
        example = guide.example();
        showing = List.of(example);
        shownExample = 0;
        direction = guide.direction();
        stage = TerminalClient.guideProgress();
        if (stage == example.steps().size()) stage = -1;
        page(Page.EXAMPLE);
    }

    private void moreExamples() {
        shownExample = (shownExample + 1) % showing.size();
        example = showing.get(shownExample);
        stage = -1;
        zoom = 1;
    }

    private void pickSite() {
        TerminalClient.pickSite(open, example, direction);
        onClose();
    }

    private void exampleControl(float x, float y) {
        int header = phone() ? 56 : 97;
        if (showing.size() > 1 && y >= header && y < header + 22 && x >= w() - 88) moreExamples();
        if (y >= h() - 105 && y < h() - 80) {
            if (x >= 23 && x < 102) stage = -1;
            else if (x >= 111 && x < 134) moveStage(-1);
            else if (x >= 202 && x < 226) moveStage(1);
            else if (x >= 240 && x < 336 && stage >= 0) findPart();
        }
        if (y >= h() - 70 && y < h() - 45) {
            int start = w() - (phone() ? 133 : 173);
            int stop = phone() ? 137 : w() - 308;
            if (x >= start && x <= w() - 23) pickSite();
            else if (activeExample() && x >= stop && x < stop + (phone() ? 83 : 121)) TerminalClient.stop(open);
            else if (x >= 23 && x < 23 + (phone() ? 107 : 144)) direction = direction.getClockWise();
        }
    }

    private void findPart() {
        var step = example.steps().get(stage);
        if (step.platform()) {
            message = t("landing_material");
            return;
        }
        if (!(step.material() instanceof net.minecraft.world.item.BlockItem)) {
            message = t("required_item", step.material().getDefaultInstance().getHoverName());
            return;
        }
        page(phone() ? Page.DETAIL : Page.INDEX);
        category(-1);
        search.setValue(BuiltInRegistries.ITEM.getKey(step.material()).toString());
        search.setFocused(false);
    }

    private void moveStage(int delta) {
        stage = Mth.clamp(stage + delta, -1, example.steps().size() - 1);
        dirty = true;
    }

    private void amount(int delta) {
        quantity = Math.floorMod(quantity + delta, QUANTITIES.length);
        confirming = false;
        message = null;
        dirty = true;
    }

    private void action(boolean copper) {
        if (pending || (copper ? !exchangeEnabled : chosen == null || !TerminalPrices.sells(chosen.id()))) return;
        if (!confirming) {
            confirming = true;
            message = t("verify");
        } else {
            confirming = false;
            pending = true;
            message = t("processing");
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new TerminalNetwork.Order(open.session(), ++sequence,
                    copper ? "" : chosen.id(), qty(), copper, copper ? null : chosen.goods()));
        }
        dirty = true;
    }

    void receipt(TerminalNetwork.Receipt receipt) {
        if (receipt.session() != open.session() || receipt.sequence() != sequence) return;
        pending = false;
        message = t("receipt." + receipt.status().name().toLowerCase(Locale.ROOT));
        dirty = true;
    }

    private void press(String pressed) {
        if (page == Page.INDEX && catalog == null && !pressed.equals("back") && !pressed.equals("wallet")) return;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.35f, .27f));
        key = pressed;
        keyTime = System.nanoTime();
        if (page == Page.TIPS) {
            switch (pressed) {
                case "up" -> tips.advance(-1);
                case "down" -> tips.advance(1);
                case "left" -> tips.topic(tips.group - 1);
                case "right", "tabs" -> tips.topic(tips.group + 1);
                case "back" -> toggleTips();
                case "accept" -> showTipItem(0);
                case "wallet" -> page(Page.WALLET);
                case "search" -> { page(Page.INDEX); search.setFocused(true); }
            }
            dirty = true;
            return;
        }
        switch (pressed) {
            case "back" -> {
                if (search.isFocused()) search.setFocused(false);
                else if (page == Page.EXAMPLE) page(phone() && chosen != null ? Page.DETAIL : Page.INDEX);
                else if (page != Page.INDEX) page(Page.INDEX);
                else onClose();
            }
            case "search" -> {
                page(Page.INDEX);
                search.setFocused(true);
            }
            case "tabs" -> {
                if (page == Page.DETAIL && !examples.isEmpty()) openExample();
                else if (page == Page.INDEX && TerminalClient.guide != null && net.minecraft.client.Minecraft.getInstance().hasShiftDown()) resumeExample();
                else { page(Page.INDEX); category(category + 1 >= catalog.categories.size() ? -1 : category + 1); }
            }
            case "wallet" -> page(page == Page.WALLET ? Page.INDEX : Page.WALLET);
            case "qty" -> amount(1);
            case "up" -> {
                if (page == Page.INDEX) select(selected - 1);
                else if (page == Page.DETAIL) pitch = Mth.clamp(pitch - 12, -30, 78);
                else if (page == Page.EXAMPLE) moreExamples();
            }
            case "down" -> {
                if (page == Page.INDEX) select(selected + 1);
                else if (page == Page.DETAIL) pitch = Mth.clamp(pitch + 12, -30, 78);
                else if (page == Page.EXAMPLE) direction = direction.getClockWise();
            }
            case "left" -> {
                if (page == Page.INDEX) category(category <= -1 ? catalog.categories.size() - 1 : category - 1);
                else if (page == Page.DETAIL) yaw -= 25;
                else if (page == Page.EXAMPLE) moveStage(-1);
                else amount(-1);
            }
            case "right" -> {
                if (page == Page.INDEX) category(category + 1 >= catalog.categories.size() ? -1 : category + 1);
                else if (page == Page.DETAIL) yaw += 25;
                else if (page == Page.EXAMPLE) moveStage(1);
                else amount(1);
            }
            case "accept" -> {
                if (search.isFocused()) search.setFocused(false);
                else if (page == Page.INDEX && chosen != null) page(Page.DETAIL);
                else if (page == Page.EXAMPLE) pickSite();
                else if (page == Page.DETAIL || page == Page.WALLET) action(page == Page.WALLET);
            }
            default -> {}
        }
        dirty = true;
    }

    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent key261) {
        int code = key261.key(), scan = key261.scancode(), mods = key261.modifiers();
        if (search.isFocused()) {
            if (code == GLFW.GLFW_KEY_ESCAPE || code == GLFW.GLFW_KEY_ENTER) {
                search.setFocused(false);
                dirty = true;
                return true;
            }
            if (search.keyPressed(key261)) { dirty = true; return true; }
        }
        if (!search.isFocused() && (code == GLFW.GLFW_KEY_G && (page == Page.INDEX || page == Page.DETAIL)
                || page == Page.TIPS && (code == GLFW.GLFW_KEY_ESCAPE || code == GLFW.GLFW_KEY_G))) {
            toggleTips();
            return true;
        }
        if (phone() || page == Page.TIPS) {
            String control = switch (code) {
                case GLFW.GLFW_KEY_LEFT -> "left";
                case GLFW.GLFW_KEY_RIGHT -> "right";
                case GLFW.GLFW_KEY_UP -> "up";
                case GLFW.GLFW_KEY_DOWN -> "down";
                case GLFW.GLFW_KEY_ENTER -> "accept";
                case GLFW.GLFW_KEY_BACKSPACE -> "back";
                case GLFW.GLFW_KEY_SLASH -> "search";
                case GLFW.GLFW_KEY_TAB -> "tabs";
                default -> "";
            };
            if (!control.isEmpty()) { press(control); return true; }
        }
        return super.keyPressed(key261);
    }

    @Override public boolean charTyped(net.minecraft.client.input.CharacterEvent typed261) {
        if (!search.isFocused()) return false;
        dirty = true;
        return search.charTyped(typed261);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void extractBackground(GuiGraphicsExtractor g, int x, int y, float ticks) {}

    @Override public void removed() {
        glass.close();
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("terminal.samidare." + key, args);
    }

    private static Component cardinal(Direction direction) { return t("direction." + direction.getName()); }
}
