package com.l1ght.samidare.block;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class BusShelterBlock extends ExportedMultiBlock {
    public static final BooleanProperty TALL = BooleanProperty.create("tall");
    private final int column;

    public BusShelterBlock(Properties properties) {
        this(properties, -1);
    }

    public BusShelterBlock(Properties properties, int column) {
        super(properties, column < 0 ? 3 : 1, 3, index -> new double[0][]);
        this.column = column;
        registerDefaultState(defaultBlockState().setValue(TALL, false));
    }

    public static int moduleColumn(String id) {
        return switch (id) {
            case "bus_shelter_left" -> 2;
            case "bus_shelter_bay" -> 1;
            case "bus_shelter_right" -> 0;
            default -> -1;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TALL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return super.getStateForPlacement(context).setValue(TALL, true);
    }

    @Override
    public List<BlockPos> cells(BlockState state, BlockPos anchor) {
        var positions = super.cells(state, anchor);
        return column >= 0 || state.getValue(TALL) ? positions : positions.subList(0, 6);
    }

    @Override
    protected double[][] boxes(BlockState state) {
        int row = MultiBlock.rowOf(state), col = column >= 0 ? column : colOf(state);
        boolean tall = column >= 0 || state.getValue(TALL);
        if (row == (tall ? 2 : 1)) {
            var roof = Shape.b(0, 7.3, 0, 16, 11.5, 16);
            var rear = Shape.b(0, 0, column >= 0 ? 14.2 : 13.3, 16, 7.3, 15.9);
            if (col == 1) return new double[][]{roof, rear};
            double x = tall == (col == 0) ? .1 : 13.3;
            return new double[][]{roof, rear, Shape.b(x, 0, 3.6, x + 2.6, 7.4, 13.3)};
        }
        var back = Shape.b(0, 0, column >= 0 ? 14.2 : 13.3, 16, 16, 15.9);
        if (col == 1) return new double[][]{back};
        double x = tall == (col == 0) ? .1 : 13.3;
        var side = Shape.b(x, 0, 3.6, x + 2.6, 16, 13.3);
        return row == 0 && column < 0 ? new double[][]{back, side, Shape.b(0, 6.8, 9.3, 16, 7.5, 13.3)}
                : new double[][]{back, side};
    }
}
