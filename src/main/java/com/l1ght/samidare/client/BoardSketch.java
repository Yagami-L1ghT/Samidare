package com.l1ght.samidare.client;

import com.l1ght.samidare.board.BoardDrawing;
import java.util.ArrayDeque;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** A draft belongs to one editing session. One snapshot per gesture, never one per mouse event. */
final class BoardSketch implements AutoCloseable {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("samidare", "drawing/proof");
    private static final int LIMIT = 32;
    static final int[] DIAMETERS = {1, 3, 5, 9, 15};
    private final BoardDrawing.Grid grid;
    private final byte[] original;
    private final ArrayDeque<byte[]> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private byte[] pixels, before;
    private int lastX, lastY;
    private boolean blank;
    private int left, top, right, bottom;
    private void redraw() {
        left = top = 0;
        right = grid.width();
        bottom = grid.height();
    }
    private DynamicTexture texture;
    int ink, tip = 1;
    BoardSketch(BoardDrawing.Grid grid, BoardDrawing image, boolean white) {
        this.grid = grid;
        ink = white ? 15 : 1;
        blank = image.empty();
        pixels = grid.blank();
        if (!image.empty()) for (int i = 0; i < pixels.length; i++) pixels[i] = (byte)image.pixel(i % grid.width(), i / grid.width());
        original = pixels.clone();
    }
    boolean changed() { return !Arrays.equals(original, pixels); }
    byte[] data() { return grid.pack(pixels).bytes(); }
    boolean canUndo() { return !undo.isEmpty(); }
    boolean canRedo() { return !redo.isEmpty(); }
    boolean painting() { return before != null; }
    void finish() {
        if (before == null) return;
        if (!Arrays.equals(before, pixels)) {
            if (undo.size() == LIMIT) undo.removeFirst();
            undo.addLast(before);
            redo.clear();
        }
        before = null;
    }
    void history(boolean forward) {
        finish();
        var source = forward ? redo : undo;
        if (source.isEmpty()) return;
        (forward ? undo : redo).addLast(pixels);
        pixels = source.removeLast();
        redraw();
    }
    void clear() {
        finish();
        before = pixels;
        pixels = grid.blank();
        finish();
        redraw();
    }
    void start(double u, double v) {
        finish();
        before = pixels.clone();
        lastX = -1;
        drag(u, v);
    }
    void drag(double u, double v) {
        if (!painting()) return;
        if (!(u >= 0 && v >= 0 && u < 1 && v < 1)) { lastX = -1; return; }
        int x = (int)(u * grid.width()), y = (int)(v * grid.height());
        if (lastX < 0) dab(x, y);
        else {
            int dx = x - lastX, dy = y - lastY, steps = Math.max(Math.abs(dx), Math.abs(dy));
            for (int i = 1; i <= steps; i++) dab(lastX + Math.round((float)i*dx/steps), lastY + Math.round((float)i*dy/steps));
        }
        lastX = x;
        lastY = y;
    }
    private void dab(int x, int y) {
        int r = DIAMETERS[tip] / 2;
        for (int dy = -r; dy <= r; dy++) for (int dx = -r; dx <= r; dx++) {
            int px = x + dx, py = y + dy;
            if (dx*dx + dy*dy > r*r + r/2 || px < 0 || px >= grid.width() || py < 0 || py >= grid.height()) continue;
            int i = py * grid.width() + px;
            if (pixels[i] == (byte)ink) continue;
            pixels[i] = (byte)ink;
            left = Math.min(left, px); top = Math.min(top, py);
            right = Math.max(right, px + 1); bottom = Math.max(bottom, py + 1);
            blank = false;
        }
    }
    float diameter(float displayWidth) { return DIAMETERS[tip] * displayWidth / grid.width(); }
    void preview(GuiGraphicsExtractor g, float width, float height) {
        int w = grid.width(), h = grid.height();
        if (texture == null) {
            if (blank) return;
            texture = new DynamicTexture("samidare:BoardSketch", w, h, false);
            Minecraft.getInstance().getTextureManager().register(ID, texture);
            redraw();
        }
        if (right > left && bottom > top) {
            var image = texture.getPixels();
            for (int y = top; y < bottom; y++) for (int x = left; x < right; x++)
                image.setPixelABGR(x, y, DrawingAtlas.abgr(pixels[y*w + x]));
            com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture.getTexture(), image,
                    0, 0, left, top, right - left, bottom - top, left, top);
            left = w; top = h; right = bottom = 0;
        }
        g.pose().pushMatrix();
        // The proof uses board units on all axes. A whole unit of depth would put the ink behind the paper.
        g.pose().translate(0, 0);
        g.pose().scale(width / w, height / h);
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, ID, 0, 0, 0f, 0f, w, h, w, h);
        g.pose().popMatrix();
    }
    @Override public void close() {
        if (texture != null) Minecraft.getInstance().getTextureManager().release(ID);
        texture = null;
    }
}
