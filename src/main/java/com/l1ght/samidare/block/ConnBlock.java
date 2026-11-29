package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ConnBlock extends FacingBlock {
    public ConnBlock(Properties p, double[]... boxes) {
        super(p, boxes);
    }

    public EnumProperty<Props.Conn> conn() {
        return Props.CONN4;
    }

    @Override
    protected double[][] boxes(BlockState s) {
        if (boxes.length == 0 || boxes[0].length < 7) return boxes;
        int c = s.getValue(conn()).ordinal();
        return java.util.Arrays.stream(boxes).filter(b -> b[6] == c).toArray(double[][]::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(conn());
    }

    protected Props.Conn compute(BlockGetter l, BlockPos p, Direction f) {
        return Conn.line(l, p, this, f);
    }

    protected BlockState connect(BlockState s, BlockGetter l, BlockPos p) {
        return s.setValue(conn(), compute(l, p, s.getValue(FACING)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockState s = super.getStateForPlacement(c);
        return s == null ? null : connect(s, c.getLevel(), c.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
        return d.getAxis().isHorizontal() ? connect(s, l, p) : s;
    }

    public static class Fixed extends ConnBlock {
        private final boolean unclipped;

        public Fixed(Properties p, double[]... boxes) {
            this(p, false, boxes);
        }

        public Fixed(Properties p, boolean unclipped, double[]... boxes) {
            super(p, boxes);
            this.unclipped = unclipped;
        }

        @Override
        protected VoxelShape computeShape(BlockState state) {
            return unclipped ? Shape.unclipped(boxes(state), state.getValue(FACING)) : super.computeShape(state);
        }

        @Override
        protected BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
            return d.getAxis().isHorizontal() && n.is(this) ? connect(s, l, p) : s;
        }
    }
}
