package com.l1ght.samidare.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;

public final class TimberFenceGateBlock extends ExportedMultiBlock.Gate {
    private final String fenceId;
    private final double[][] closed;
    private final double top;

    public TimberFenceGateBlock(Properties properties, String id, int height, double[][] closed) {
        super(properties, 1, height);
        woodenSound();
        fenceId = id.substring(0, id.length() - "_gate".length());
        this.closed = closed;
        top = id.contains("kenninji") ? 10.1 : 12.15;
    }

    boolean joins(BlockState gate, BlockState panel, Direction side) {
        return side.getAxis() != gate.getValue(FACING).getAxis()
                && net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(panel.getBlock()).getPath().equals(fenceId);
    }

    @Override
    protected double[][] boxes(BlockState state) {
        if (!state.getValue(OPEN)) {
            return rowOf(state) == 0 ? closed
                    : new double[][]{Shape.b(0, 0, 7, 16, top, 9.2)};
        }
        double height = h == 1 ? closed[0][4] : rowOf(state) == 0 ? 16 : top;
        return new double[][]{Shape.b(-.9, rowOf(state) == 0 ? closed[0][1] : 0,
                -7.9, .9, height, 8.05)};
    }
}
