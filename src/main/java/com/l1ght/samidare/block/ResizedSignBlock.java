package com.l1ght.samidare.block;

import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class ResizedSignBlock extends ExportedMultiBlock {
    public static final BooleanProperty LARGE = BooleanProperty.create("large");

    public ResizedSignBlock(Properties properties, int width, int height, IntFunction<double[][]> legacyOutlines) {
        super(properties, width, height, legacyOutlines);
        registerDefaultState(defaultBlockState().setValue(LARGE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LARGE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return super.getStateForPlacement(context).setValue(LARGE, true);
    }

    @Override
    public List<BlockPos> cells(BlockState state, BlockPos anchor) {
        var positions = super.cells(state, anchor);
        if (state.getValue(LARGE)) return positions;
        if (w == 1) return positions.subList(0, 2);
        return List.of(positions.get(0), positions.get(1), positions.get(w), positions.get(w + 1));
    }

    @Override
    public BlockState memberAt(BlockState state, int index) {
        return state.getValue(LARGE) || w == 1 ? super.memberAt(state, index) : member(state, index % 2, index / 2);
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        if (state.getValue(LARGE) || w == 1 || mirror == net.minecraft.world.level.block.Mirror.NONE) {
            return super.mirror(state, mirror);
        }
        return member(state.setValue(FACING, mirror.mirror(state.getValue(FACING))), 1 - colOf(state), rowOf(state));
    }
    @Override
    public boolean memberMatches(BlockState state, BlockState group, BlockPos pos, BlockPos anchor) {
        return super.memberMatches(state, group, pos, anchor) && state.getValue(LARGE) == group.getValue(LARGE);
    }

    @Override
    protected boolean needsSupport(int col) {
        // The middle cell of the enlarged notice board contains no foot.
        return w == 1 || col != 1;
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction direction,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        if (!state.getValue(LARGE) && colOf(state) == 1 && MultiBlock.rowOf(state) == 0
                && direction == Direction.DOWN
                && !neighbor.isFaceSturdy(level, neighborPos, Direction.UP, SupportType.CENTER)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    protected double[][] boxes(BlockState state) {
        int row = MultiBlock.rowOf(state);
        int col = colOf(state);
        if (!state.getValue(LARGE)) return super.boxes(state);
        if (w == 1) {
            return switch (row) {
                case 0 -> new double[][]{Shape.b(4.2, 0, 4.2, 11.8, 2.6, 11.8),
                        Shape.b(7.25, 2.6, 7.25, 8.75, 16, 8.75),
                        Shape.b(4.6, 4.7, 6.7, 11.4, 14.6, 9.3)};
                case 1 -> new double[][]{Shape.b(7.25, 0, 7.25, 8.75, 16, 8.75)};
                default -> new double[][]{Shape.b(7.25, 0, 7.25, 8.75, 10, 8.75),
                        Shape.b(2, 4, 7.05, 14, 16, 8.95)};
            };
        }
        var boxes = new java.util.ArrayList<double[]>();
        double x = 16 * col, y = 16 * row;
        if (col != 1) {
            double post = col == 0 ? 3 : 43.5;
            if (row == 0) {
                double pad = col == 0 ? 1.2 : 8.2;
                boxes.add(Shape.b(pad, 0, 5, pad + 6.6, 1.65, 11.6));
            }
            boxes.add(Shape.b(post - x, 0, 6.8, post + 3 - x, Math.min(16, 40.8 - y), 9.8));
        }
        if (row == 0) {
            boxes.add(Shape.b(Math.max(0, 5.925 - x), 9, 7.4, Math.min(16, 42.075 - x), 10.2, 9.2));
            boxes.add(Shape.b(Math.max(0, 3.3 - x), 15.6, 3.8, Math.min(16, 44.7 - x), 16, 10.1));
        } else {
            boxes.add(Shape.b(Math.max(0, 2.4 - x), 0, 3.8, Math.min(16, 45.6 - x), Math.min(16, 40.5 - y), 10.3));
        }
        if (row == 2) boxes.add(Shape.b(Math.max(0, .3 - x), 5.5, -.4,
                Math.min(16, 47.7 - x), 10.15, 14.6));
        return boxes.toArray(double[][]::new);
    }
}
