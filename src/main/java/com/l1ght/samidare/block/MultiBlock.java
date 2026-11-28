package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.phys.shapes.VoxelShape;

public class MultiBlock extends FacingBlock {
    public final int w, h;

    private static final ThreadLocal<Integer> HEIGHT = ThreadLocal.withInitial(() -> 3);

    private static Properties height(Properties p, int h) {
        HEIGHT.set(h);
        return p;
    }

    public MultiBlock(Properties p, int w, int h, double[]... boxes) {
        super(height(p, h), boxes);
        this.w = w;
        this.h = h;
        BlockState s = defaultBlockState();
        if (s.hasProperty(col())) s = s.setValue(col(), 0);
        if (s.hasProperty(Props.ROW)) s = s.setValue(Props.ROW, 0);
        registerDefaultState(s);
    }

    public static int rowOf(BlockState s) {
        return s.hasProperty(Props.ROW) ? s.getValue(Props.ROW) : 0;
    }

    public net.minecraft.world.level.block.state.properties.IntegerProperty col() {
        return Props.COL;
    }

    protected boolean hasCol() {
        return true;
    }

    public int colOf(BlockState s) {
        return s.hasProperty(col()) ? s.getValue(col()) : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        if (hasCol()) b.add(col());
        if (HEIGHT.get() > 1) b.add(Props.ROW);
    }

    public BlockPlaceContext placementContext(BlockPlaceContext context) {
        return context;
    }

    public static Direction west(Direction facing) {
        return facing.getCounterClockWise();
    }

    public static boolean anchor(BlockState s) {
        return (s.getBlock() instanceof MultiBlock m ? m.colOf(s) : s.getValue(Props.COL)) == 0 && rowOf(s) == 0;
    }

    public BlockPos anchorPos(BlockState s, BlockPos p) {
        return p.relative(west(s.getValue(FACING)), -colOf(s)).below(rowOf(s));
    }

    public List<BlockPos> cells(Direction facing, BlockPos anchor) {
        List<BlockPos> out = new ArrayList<>(w * h);
        for (int r = 0; r < h; r++)
            for (int c = 0; c < w; c++) out.add(anchor.relative(west(facing), c).above(r));
        return out;
    }

    public List<BlockPos> cells(BlockState state, BlockPos anchor) {
        return cells(state.getValue(FACING), anchor);
    }

    public BlockState member(BlockState state, int col, int row) {
        BlockState s = state.hasProperty(col()) ? state.setValue(col(), col) : state;
        return s.hasProperty(Props.ROW) ? s.setValue(Props.ROW, row) : s;
    }

    public BlockState memberAt(BlockState state, int index) {
        return member(state, index % w, index / w);
    }

    public boolean memberMatches(BlockState state, BlockState group, BlockPos p, BlockPos anchor) {
        return state.is(this) && state.getValue(FACING) == group.getValue(FACING) && anchorPos(state, p).equals(anchor);
    }

    public boolean isComplete(Level level, BlockState state, BlockPos anchor) {
        for (BlockPos pos : cells(state, anchor)) {
            if (!level.hasChunkAt(pos) || !memberMatches(level.getBlockState(pos), state, pos, anchor)) return false;
        }
        return true;
    }

    public boolean hasSupport(Level level, BlockPos anchor, Direction facing) {
        for (int col = 0; col < w; col++) {
            if (!needsSupport(col)) continue;
            BlockPos support = anchor.relative(west(facing), col).below();
            if (!level.getBlockState(support).isFaceSturdy(level, support, Direction.UP, SupportType.CENTER)) return false;
        }
        return true;
    }

    protected boolean needsSupport(int col) {
        return true;
    }

    public void setAll(Level l, BlockState s, BlockPos p, UnaryOperator<BlockState> op) {
        BlockPos anchor = anchorPos(s, p);
        if (!isComplete(l, s, anchor)) return;
        for (BlockPos q : cells(s, anchor)) {
            BlockState o = l.getBlockState(q);
            l.setBlock(q, op.apply(o), UPDATE_ALL);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        super.onRemove(state, level, pos, replacement, moved);
        if (level.isClientSide || replacement.is(this)) return;
        BlockPos anchor = anchorPos(state, pos);
        for (BlockPos other : cells(state, anchor)) {
            if (!other.equals(pos) && level.hasChunkAt(other)
                    && memberMatches(level.getBlockState(other), state, other, anchor)) {
                level.setBlock(other, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
            }
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
            net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN && rowOf(state) == 0 && needsSupport(colOf(state))
                && !neighbor.isFaceSturdy(level, neighborPos, Direction.UP, SupportType.CENTER)) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    @Override
    protected VoxelShape computeShape(BlockState s) {
        return Shape.of(boxes(s), s.getValue(FACING), -16 * colOf(s), 16 * rowOf(s));
    }

    @Override
    public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState state) {
        return net.minecraft.world.level.material.PushReaction.BLOCK;
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        BlockState out = super.mirror(state, mirror);
        return mirror == net.minecraft.world.level.block.Mirror.NONE || w == 1 ? out
                : out.setValue(col(), w - 1 - colOf(state));
    }
}
