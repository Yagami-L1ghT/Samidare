package com.l1ght.samidare.client;

import com.l1ght.samidare.board.Board;
import com.l1ght.samidare.board.BoardDrawing;
import org.lwjgl.glfw.GLFW;
import com.l1ght.samidare.board.BoardPackets;
import com.l1ght.samidare.board.BoardStyle;
import com.l1ght.samidare.board.ClassroomBoardBlock;
import com.l1ght.samidare.board.SignTextPackets;
import com.l1ght.samidare.board.WritableSignBlock;
import com.l1ght.samidare.client.BoardPaper.Key;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** No chat formatting: the board owns its ink, glow, palette and available typography. */
public final class BoardEditor extends BoardFormattingScreen {
    private final BoardLayout.Face face;
    private final BoardPackets.Open board;
    private final SignTextPackets.Open sign;
    private final boolean raised, palette;
    private String text;
    private int color, areaHeight, previewX;
    private boolean background, glowing, drawing;
    private BoardSketch sketch;
    private Key undo, redo;
    private float canvasX, canvasY, canvasW, canvasH;

    public static void open(BoardPackets.Open data) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.hasChunkAt(data.pos())) return;
        var state = mc.level.getBlockState(data.pos());
        var block = state.getBlock();
        var face = BoardLayout.Face.board(block instanceof ClassroomBoardBlock, data.kind() == Board.Kind.SIGN, data.w(), data.h());
        var editor = new BoardEditor(data, null, face);
        var grid = BoardDrawing.grid(state, data.w(), data.h());
        if (grid != null) {
            var image = BoardDrawing.decode(data.ink(), grid.width(), grid.height());
            if (image == null) return;
            editor.sketch = new BoardSketch(grid, image, data.kind() == Board.Kind.WHITE);
        }
        mc.setScreen(editor);
    }
    public static void open(SignTextPackets.Open data) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.hasChunkAt(data.pos())) return;
        var state = mc.level.getBlockState(data.pos());
        if (!(state.getBlock() instanceof WritableSignBlock block)) return;
        if (block instanceof com.l1ght.samidare.board.MenuNorenBlock curtain) {
            mc.setScreen(new MenuNorenEditor(data, curtain));
            return;
        }
        var root = block.anchor(mc.level, data.pos(), state);
        var face = BoardLayout.Face.sign(block, block.length(mc.level, root, state));
        mc.setScreen(new BoardEditor(null, data, face));
    }
    private BoardEditor(BoardPackets.Open board, SignTextPackets.Open sign, BoardLayout.Face face) {
        super(Component.translatable(board == null ? "screen.samidare.sign_text" : "screen.samidare.board"),
                board == null ? sign.style() : board.style(), board == null ? sign.size() : board.size(), .8f);
        this.face = face;
        this.board = board;
        this.sign = sign;
        raised = face.mode() == BoardLayout.Mode.LETTERS;
        palette = raised || sign != null;
        text = sign == null ? board.text() : sign.text();
        color = sign == null ? board.color() : sign.color();
        glowing = sign == null ? board.glowing() : sign.glowing();
        background = raised && board.bg();
    }
    @Override protected void init() {
        panel(drawing ? 370 : 243);
        if (sketch != null) {
            sketch.finish();
            int toggle = Math.min(82, panel / 4);
            addRenderableWidget(new Key(left + panel - toggle, top - 18, toggle, 16, label(drawing ? "write" : "draw"), b -> {
                drawing = !drawing;
                rebuildWidgets();
            }));
            if (drawing) { initDrawing(); return; }
        }
        int controlsY = bottom - 65 - (palette ? 23 : 0);
        areaHeight = controlsY - top - 21;
        int inputWidth = (panel - 14) / 2;
        previewX = left + inputWidth + 11;
        int limit = raised ? BoardStyle.LETTER_LIMIT : sign == null ? BoardStyle.BOARD_LIMIT : BoardStyle.PRINT_LIMIT;
        var input = paper.lines(font, left, top, inputWidth, areaHeight, title, limit);
        input.setValue(text);
        input.setValueListener(value -> text = BoardStyle.clean(value, limit, true));
        addWidget(input);
        addRenderableOnly(paper.sheet(input, font, limit));
        setInitialFocus(input);
        controls(controlsY, face.defaultAlign(), !raised, this::save);
        if (!palette) return;
        int y = controlsY + 43;
        int toggle = Math.min(83, panel / 5);
        int available = panel - (raised ? 2 : 1) * (toggle + 3);
        for (int i = 0; i < Board.PALETTE.length; i++) {
            int index = i, x = left + available * i / 16;
            addRenderableWidget(new Swatch(x, y, left + available * (index + 1) / 16 - x - 1, Board.PALETTE[i]));
        }
        if (raised) addRenderableWidget(new Key(left + panel - toggle * 2 - 3, y, toggle, 18, toggle("background", background), b -> {
            background = !background;
            b.setMessage(toggle("background", background));
        }));
        addRenderableWidget(new Key(left + panel - toggle, y, toggle, 18, toggle("glow", glowing), b -> {
            glowing = !glowing;
            b.setMessage(toggle("glow", glowing));
        }));
    }
    private static Component toggle(String key, boolean on) {
        return Component.translatable("screen.samidare.board." + key + (on ? "_on" : "_off"));
    }
    private final class Swatch extends Button {
        final int paint;
        Swatch(int x, int y, int w, int paint) {
            super(x, y, w, 18, Component.literal(String.format("#%06X", paint)), b -> color = paint, DEFAULT_NARRATION);
            this.paint = paint;
            setTooltip(Tooltip.create(getMessage()));
        }
        @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float tick) {
            int x = getX(), y = getY();
            int inset = paint == color ? 3 : 1;
            g.fill(x, y, x + width, y + height, isHoveredOrFocused() ? BoardPaper.SEAL : paint == color ? BoardPaper.INK : 0xFFAB9D80);
            if (paint == color) g.fill(x + 2, y + 2, x + width - 2, y + height - 2, 0xFFFFFDF3);
            g.fill(x + inset, y + inset, x + width - inset, y + height - inset, paint | 0xFF000000);
        }
    }
    private void save() {
        if (board != null) {
            boolean changed = sketch != null && sketch.changed();
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new BoardPackets.Edit(board.pos(), text, color, background, glowing, size, style,
                    board.revision(), changed, changed ? sketch.data() : new byte[0]));
        }
        else net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new SignTextPackets.Edit(sign.pos(), text, color, glowing, size, style));
        onClose();
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float tick) {
        super.extractRenderState(g, mx, my, tick);
        var plan = BoardLayout.get(font, face, text, size, style);
        int ink = sign != null ? color : board.kind().ink;
        int bg = raised ? background ? 0xFF000000 | color : 0xFF334354
                : sign != null ? contrast(ink) : board.kind() == Board.Kind.WHITE ? 0xFFEBEAE4 : 0xFF243F37;
        if (face.mode() == BoardLayout.Mode.FASCIA) bg = 0xFFF5E9CC;
        int px = drawing ? left : previewX;
        preview(g, px, top, left + panel - px, areaHeight, face.w(), face.h(), bg, () -> {
            if (sketch != null) sketch.preview(g, face.w(), face.h());
            if (face.mode() == BoardLayout.Mode.FASCIA) {
                g.pose().pushMatrix();
                g.pose().scale(1f / 64, 1f / 64);
                for (int i = 1; i < face.w(); i++) g.fill(i * 64 - 1, 0, i * 64 + 1, 64, 0xFF30313A);
                g.pose().popMatrix();
            }
            Draw261.gui(g,(pose,out)->plan.drawPreview(pose,out,ink));
        });
        if (drawing) {
            undo.active = sketch.canUndo();
            redo.active = sketch.canRedo();
            if (inside(mx, my)) cursor(g, mx, my);
            return;
        }
        int y = top + areaHeight + 5;
        if (sketch == null || font.width(label("preview")) + 20 <= left + panel - previewX - Math.min(82, panel / 4))
            BoardPaper.heading(g, font, label("preview"), previewX, top - 14, true);
        g.text(font, label(face.mode() == BoardLayout.Mode.COLUMN ? "vertical" : "rows", plan.rows()), previewX, y, BoardPaper.PENCIL, false);
        if (plan.reduced()) {
            var fit = label("fit");
            g.text(font, fit, left + panel - font.width(fit), y, BoardPaper.SEAL, false);
        }
    }
    private void initDrawing() {
        areaHeight = bottom - top - 68;
        float scale = Math.min((panel - 6) / face.w(), (areaHeight - 6) / face.h());
        canvasW = scale * face.w(); canvasH = scale * face.h();
        canvasX = left + (panel - canvasW) / 2;
        canvasY = top + (areaHeight - canvasH) / 2;
        int y = bottom - 64;
        for (int i = 1; i <= 15; i++) {
            int paint = i, x = left + (i - 1) * panel / 15;
            var key = new Button(x, y, left + i * panel / 15 - x - 1, 16,
                    Component.literal(String.format("#%06X", BoardDrawing.color(i) & 0xffffff)), b -> sketch.ink = paint, supply -> supply.get()) {
                @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float tick) {
                    int l = getX(), t = getY(), r = l + getWidth();
                    int inset = sketch.ink == paint ? 3 : 1;
                    g.fill(l, t, r, t + 16, isHoveredOrFocused() ? BoardPaper.SEAL : sketch.ink == paint ? BoardPaper.INK : 0xffaa9d81);
                    g.fill(l + 2, t + 2, r - 2, t + 14, 0xfffff9e6);
                    g.fill(l + inset, t + inset, r - inset, t + 16 - inset, BoardDrawing.color(paint));
                }
            };
            key.setTooltip(Tooltip.create(key.getMessage()));
            addRenderableWidget(key);
        }
        int cell = (panel + 3) / 4;
        undo = addRenderableWidget(new Key(left, bottom - 43, cell - 3, 18, label("undo"), b -> sketch.history(false)));
        redo = addRenderableWidget(new Key(left + cell, bottom - 43, cell - 3, 18, label("redo"), b -> sketch.history(true)));
        addRenderableWidget(new Key(left + 2*cell, bottom - 43, cell - 3, 18, label("clear"), b -> sketch.clear()));
        addRenderableWidget(new Key(left + 3*cell, bottom - 43, panel - 3*cell, 18, brushLabel(), b -> {
            sketch.tip = Math.floorMod(sketch.tip + (net.minecraft.client.Minecraft.getInstance().hasShiftDown() ? -1 : 1), BoardSketch.DIAMETERS.length);
            b.setMessage(brushLabel());
        }));
        int half = (panel - 4) / 2;
        addRenderableWidget(new Key(left, bottom - 20, half, 20, Component.translatable("gui.done"), b -> save()).icon(Key.DONE));
        addRenderableWidget(new Key(left + panel - half, bottom - 20, half, 20, Component.translatable("gui.cancel"), b -> onClose()).icon(Key.CANCEL));
    }
    private Component brushLabel() { return label("brush", BoardSketch.DIAMETERS[sketch.tip]); }
    private boolean inside(double x, double y) { return x >= canvasX && x < canvasX + canvasW && y >= canvasY && y < canvasY + canvasH; }
    private void cursor(GuiGraphicsExtractor g, int x, int y) {
        int r = Math.max(1, Math.round(sketch.diameter(canvasW) / 2));
        g.enableScissor((int)canvasX, (int)canvasY, Math.round(canvasX + canvasW), Math.round(canvasY + canvasH));
        for (int dy = -r; dy <= r; dy++) {
            int span = (int)Math.sqrt(r*r - dy*dy);
            g.fill(x - span, y + dy, x + span + 1, y + dy + 1, BoardDrawing.color(sketch.ink));
        }
        g.disableScissor();
    }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent mouse261, boolean doubleClick261) {
        double x = mouse261.x(), y = mouse261.y();
        int button = mouse261.button();
        if (drawing && button == 0 && inside(x, y)) {
            sketch.start((x - canvasX) / canvasW, (y - canvasY) / canvasH);
            return true;
        }
        return super.mouseClicked(mouse261, doubleClick261);
    }
    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent mouse261, double dx, double dy) {
        double x = mouse261.x(), y = mouse261.y();
        int button = mouse261.button();
        if (drawing && button == 0 && sketch.painting()) {
            sketch.drag((x - canvasX) / canvasW, (y - canvasY) / canvasH);
            return true;
        }
        return super.mouseDragged(mouse261, dx, dy);
    }
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent mouse261) {
        double x = mouse261.x(), y = mouse261.y();
        int button = mouse261.button();
        if (drawing && button == 0 && sketch.painting()) { sketch.finish(); return true; }
        return super.mouseReleased(mouse261);
    }
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent key261) {
        int key = key261.key(), scanCode = key261.scancode(), modifiers = key261.modifiers();
        if (drawing && net.minecraft.client.Minecraft.getInstance().hasControlDown() && (key == GLFW.GLFW_KEY_Z || key == GLFW.GLFW_KEY_Y)) {
            sketch.history(key == GLFW.GLFW_KEY_Y || net.minecraft.client.Minecraft.getInstance().hasShiftDown());
            return true;
        }
        return super.keyPressed(key261);
    }
    @Override public void removed() {
        if (sketch != null) sketch.close();
        super.removed();
    }
    private static int contrast(int color) {
        int light = (color >> 16 & 255) * 3 + (color >> 8 & 255) * 6 + (color & 255);
        return light > 1350 ? 0xFF283530 : 0xFFEAE5D8;
    }
}
