package com.l1ght.samidare.block;

import net.minecraft.world.level.block.state.BlockState;

public final class OfficeDeskBlock extends ConnBlock {
    private static final double[] TOP = Shape.b(0, 15.1, 0, 16, 16, 16);
    private static final double[] RIGHT_DRAWERS = Shape.b(10.2, 0, .8, 15.6, 15.2, 15.6);
    private static final double[] LEFT_DRAWERS = Shape.b(.4, 0, .8, 5.8, 15.2, 15.6);

    public OfficeDeskBlock(Properties properties) { super(properties); }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        var state = defaultBlockState().setValue(FACING, EdgePlacement.front(context));
        var aligned = EdgePlacement.extend(context, state, (neighbor, end) -> neighbor.is(this),
                neighbor -> state.setValue(FACING, neighbor.getValue(FACING)));
        return connect(aligned, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected double[][] boxes(BlockState state) {
        return switch (state.getValue(conn())) {
            case LEFT -> new double[][]{TOP, RIGHT_DRAWERS, back(0, 10.2)};
            case RIGHT -> new double[][]{TOP, LEFT_DRAWERS, back(5.8, 16)};
            case MIDDLE -> new double[][]{TOP, back(0, 16), Shape.b(7.4, 0, 14.35, 8.6, 5.2, 15.5)};
            default -> new double[][]{TOP, RIGHT_DRAWERS, back(1.2, 10.2), Shape.b(.4, 0, 1.2, 1.2, 15.2, 15.6)};
        };
    }

    private static double[] back(double left, double right) {
        return Shape.b(left, 5.2, 14.6, right, 15.2, 15.2);
    }
}
