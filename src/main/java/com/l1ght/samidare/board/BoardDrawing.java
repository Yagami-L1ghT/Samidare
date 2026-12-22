package com.l1ght.samidare.board;

import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/** One immutable, palette-indexed image. Zero is unpainted. Only the visible result goes on disk. */
public final class BoardDrawing {
    private static final int MAX_PIXELS = 40960;
    public static final int MAX_BYTES = MAX_PIXELS / 2 + 4;
    public static final BoardDrawing EMPTY = new BoardDrawing(new byte[0]);
    private static final int[] PALETTE = {0, 0xFFF8F4DD, 0xFFFFD967, 0xFFFF9856, 0xFFED544E, 0xFFF890A9,
            0xFFC09AE5, 0xFF83CDF3, 0xFF83E5BF, 0xFFAFCF5E, 0xFF227C58, 0xFF274898, 0xFF7D4090,
            0xFF864731, 0xFF747777, 0xFF232933};
    public static int color(int ink) { return PALETTE[ink]; }
    private final byte[] packed;
    private final int hash;
    public final int width, height;
    private BoardDrawing(byte[] data) {
        packed = data;
        width = data.length == 0 ? 0 : dimension(data, 0);
        height = data.length == 0 ? 0 : dimension(data, 2);
        hash = Arrays.hashCode(data);
    }
    private static int dimension(byte[] data, int i) { return (data[i] & 255) << 8 | data[i + 1] & 255; }
    public boolean empty() { return packed.length == 0; }
    public byte[] bytes() { return packed.clone(); }
    public int pixel(int x, int y) {
        int i = y * width + x;
        return (packed[4 + (i >> 1)] >>> ((i & 1) * 4)) & 15;
    }
    @Override public boolean equals(Object obj) {
        return this == obj || obj instanceof BoardDrawing d && hash == d.hash && Arrays.equals(packed, d.packed);
    }
    @Override public int hashCode() { return hash; }

    public record Grid(int cols, int rows, int tileW, int tileH) {
        public int width() { return cols * tileW; }
        public int height() { return rows * tileH; }
        public byte[] blank() { return new byte[width() * height()]; }
        public BoardDrawing tile(byte[] pixels, int col, int row) {
            return BoardDrawing.pack(pixels, width(), row * tileH * width() + col * tileW, tileW, tileH);
        }
        public BoardDrawing pack(byte[] pixels) { return BoardDrawing.pack(pixels, width(), 0, width(), height()); }
        public void copy(BoardDrawing tile, byte[] pixels, int col, int row) {
            if (tile.empty()) return;
            int start = row * tileH * width() + col * tileW;
            for (int y = 0; y < tileH; y++) for (int x = 0; x < tileW; x++) {
                pixels[start + y * width() + x] = (byte)tile.pixel((2*x+1)*tile.width/(2*tileW), (2*y+1)*tile.height/(2*tileH));
            }
        }
    }
    // Preserve square pixels across joins. The largest serverbound edit still fits with 2048 CJK characters.
    public static Grid grid(BlockState state, int w, int h) {
        if (state.getBlock() instanceof ClassroomBoardBlock) return new Grid(1, 1, 256, 140);
        if (state.getBlock() instanceof StandingBoardBlock) return new Grid(1, 1, 246, 164);
        if (state.getBlock() instanceof BoardBlock wall && wall.kind != Board.Kind.SIGN && w > 0 && h > 0 && w <= 16 && h <= 8) {
            int side = Math.min(128, (int)Math.sqrt(MAX_PIXELS / (w*h))) & ~1;
            return new Grid(w, h, side, side);
        }
        return null;
    }
    private static BoardDrawing pack(byte[] pixels, int stride, int start, int w, int h) {
        byte[] result = null;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x += 2) {
            int i = start + y * stride + x;
            int two = pixels[i] | pixels[i + 1] << 4;
            if (two == 0) continue;
            if (result == null) {
                result = new byte[4 + w*h/2];
                result[0] = (byte)(w >> 8); result[1] = (byte)w;
                result[2] = (byte)(h >> 8); result[3] = (byte)h;
            }
            result[4 + (y*w + x)/2] = (byte)two;
        }
        return result == null ? EMPTY : new BoardDrawing(result);
    }
    public static BoardDrawing decode(byte[] data, int w, int h) {
        if (data.length == 0) return EMPTY;
        if (data.length > MAX_BYTES || data.length < 5 || w <= 0 || h <= 0 || (w & 1) != 0
                || w > 2048 || h > 1024 || data.length != 4 + w*h/2 || dimension(data, 0) != w || dimension(data, 2) != h) return null;
        for (int i = 4; i < data.length; i++) if (data[i] != 0) return new BoardDrawing(data.clone());
        return EMPTY;
    }
    void save(CompoundTag tag) {
        if (empty()) tag.remove("ink_v1");
        else tag.putByteArray("ink_v1", bytes());
    }
    static BoardDrawing load(CompoundTag tag, BlockState state) {
        if (!(tag.get("ink_v1") instanceof net.minecraft.nbt.ByteArrayTag)) return EMPTY;
        var grid = grid(state, 1, 1);
        if (grid == null) return EMPTY;
        byte[] data = tag.getByteArray("ink_v1").orElseGet(() -> new byte[0]);
        if (data.length < 5 || data.length > MAX_BYTES) return EMPTY;
        int w = grid.tileW, h = grid.tileH;
        if (state.getBlock() instanceof BoardBlock) {
            w = h = dimension(data, 0);
            if (w < 16 || w > 128) return EMPTY;
        }
        var image = decode(data, w, h);
        return image == null ? EMPTY : image;
    }

    /** Rectangular boards keep their ink locally. Moving the text anchor never copies a whole mural to every cell. */
    static final class Surface {
        final Grid grid;
        final BoardBlockEntity[] cells;
        final long revision;
        Surface(BoardBlockEntity root, Board.Rect rect, Grid grid) {
            this.grid = grid;
            cells = new BoardBlockEntity[grid.cols * grid.rows];
            var right = Board.right(root.getBlockState().getValue(HorizontalDirectionalBlock.FACING));
            long stamp = root.getBlockPos().asLong() * 31 + root.getBlockState().hashCode();
            stamp = stamp * 31 + grid.hashCode();
            stamp = stamp * 31 + root.text.hashCode();
            stamp = stamp * 31 + root.style.bits();
            stamp = stamp * 31 + Float.floatToIntBits(root.size);
            for (int y = 0; y < grid.rows; y++) for (int x = 0; x < grid.cols; x++) {
                var p = rect.topLeft().relative(right, x).below(y);
                if (!rect.cells().contains(p) || !(root.getLevel().getBlockEntity(p) instanceof BoardBlockEntity cell)) {
                    revision = 0;
                    return;
                }
                cells[y * grid.cols + x] = cell;
                stamp = stamp * 1000003L + cell.drawing.hashCode();
            }
            revision = stamp == 0 ? 1 : stamp;
        }
        BoardDrawing read() {
            if (cells.length == 1 && (cells[0].drawing.empty() || cells[0].drawing.width == grid.width())) return cells[0].drawing;
            byte[] pixels = null;
            for (int i = 0; i < cells.length; i++) if (!cells[i].drawing.empty()) {
                if (pixels == null) pixels = grid.blank();
                grid.copy(cells[i].drawing, pixels, i % grid.cols, i / grid.cols);
            }
            return pixels == null ? EMPTY : grid.pack(pixels);
        }
        void write(BoardDrawing image) {
            byte[] pixels = grid.blank();
            if (!image.empty()) for (int i = 0; i < pixels.length; i++) pixels[i] = (byte)image.pixel(i % grid.width(), i / grid.width());
            for (int i = 0; i < cells.length; i++) {
                var tile = image.empty() ? EMPTY : grid.tile(pixels, i % grid.cols, i / grid.cols);
                var old = cells[i].drawing;
                if (old.equals(tile)) continue;
                // A wall can grow between edits. Preserve original detail on untouched cells.
                if (!image.empty() && !old.empty() && old.width != grid.tileW) {
                    var one = new Grid(1, 1, grid.tileW, grid.tileH);
                    byte[] projected = one.blank();
                    one.copy(old, projected, 0, 0);
                    if (one.pack(projected).equals(tile)) continue;
                }
                cells[i].drawing = tile;
                if (i > 0) cells[i].update();
            }
        }
    }
    static Surface surface(BoardBlockEntity root, Board.Rect rect) {
        var grid = grid(root.getBlockState(), rect.w(), rect.h());
        return grid == null ? null : new Surface(root, rect, grid);
    }
}
