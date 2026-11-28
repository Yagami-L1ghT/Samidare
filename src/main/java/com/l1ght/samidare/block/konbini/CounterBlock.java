package com.l1ght.samidare.block.konbini;

import com.l1ght.samidare.block.Conn;
import com.l1ght.samidare.block.ConnBlock;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.block.Shape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CounterBlock extends ConnBlock {
    private static final double[][] LINE = {Shape.b(0, 0, 0.5, 16, 16, 15.6)};
    private static final double[][] OUTER = {Shape.b(0, 0, 0.5, 15.5, 16, 15.5), Shape.b(.5, 0, 15.5, 15.5, 16, 16)};
    private static final double[][] INNER = {Shape.b(0, 0, 0.5, 15.5, 16, 15.5), Shape.b(.5, 0, 0, 15.5, 16, .5)};

    public CounterBlock(Properties p) {
        super(p, LINE);
    }

    public CounterBlock(Properties p, double[]... boxes) {
        super(p, boxes);
    }

    @Override
    public EnumProperty<Props.Conn> conn() {
        return Props.CONN6;
    }

    @Override
    protected Props.Conn compute(BlockGetter l, BlockPos p, Direction f) {
        Props.Conn corner = Conn.corner(l, p, this, f, f.getClockWise(), f.getCounterClockWise());
        if (!corner.linear()) return corner;
        return Props.Conn.of(connected(l, p, f, f.getClockWise()), connected(l, p, f, f.getCounterClockWise()));
    }

    private boolean connected(BlockGetter level, BlockPos pos, Direction facing, Direction side) {
        BlockState neighbor = level.getBlockState(pos.relative(side));
        if (!neighbor.is(this)) return false;
        Props.Conn shape = neighbor.getValue(Props.CONN6);
        if (shape.linear()) return neighbor.getValue(FACING) == facing;

        Direction base = modelFacing(neighbor);
        Direction back = side.getOpposite();
        Direction turn = shape.outer() ? base.getOpposite() : base;
        Direction otherFront = shape.outer() ? base.getClockWise() : base.getCounterClockWise();
        return (back == base.getCounterClockWise() && facing == base) || (back == turn && facing == otherFront);
    }

    public static Direction modelFacing(BlockState state) {
        Direction facing = state.getValue(FACING);
        return switch (state.getValue(Props.CONN6)) {
            case OUTER_FLIP -> facing.getCounterClockWise();
            case INNER_FLIP -> facing.getClockWise();
            default -> facing;
        };
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        Props.Conn shape = state.getValue(Props.CONN6);
        double[][] outline = shape.linear() || boxes != LINE ? boxes : shape.outer() ? OUTER : INNER;
        return Shape.unclipped(outline, modelFacing(state));
    }
}
