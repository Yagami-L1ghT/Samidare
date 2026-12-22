package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class TramCarBlock extends MultiBlock {
    public static final int WIDTH = 3, HEIGHT = 3, LENGTH = 5;
    public static final IntegerProperty X = IntegerProperty.create("model_x", 0, WIDTH - 1);
    public static final IntegerProperty Z = IntegerProperty.create("model_z", 0, LENGTH - 1);

    private final double[][] body;

    public TramCarBlock(Properties properties, boolean middle) {
        super(properties, 1, 1);
        body = middle
                ? new double[][]{Shape.b(4, 0, 4, 44, 44, 76), Shape.b(7, 3.5, 0, 41, 41, 4), Shape.b(7, 3.5, 76, 41, 41, 80)}
                : new double[][]{Shape.b(4, 0, 2, 44, 44, 76), Shape.b(6, 2, 0, 42, 41, 2), Shape.b(7, 3.5, 76, 41, 41, 80)};
        registerDefaultState(defaultBlockState().setValue(X, 1).setValue(Props.ROW, 0).setValue(Z, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, Props.ROW, X, Z);
    }

    @Override
    public List<BlockPos> cells(Direction facing, BlockPos anchor) {
        var out = new ArrayList<BlockPos>(WIDTH * HEIGHT * LENGTH);
        for (int z = 0; z < LENGTH; z++)
            for (int row = 0; row < HEIGHT; row++)
                for (int x = 0; x < WIDTH; x++)
                    out.add(anchor.relative(facing.getClockWise(), x - 1).above(row).relative(facing.getOpposite(), z));
        return out;
    }

    @Override
    public BlockState memberAt(BlockState state, int index) {
        return state.setValue(X, index % WIDTH).setValue(Props.ROW, index / WIDTH % HEIGHT).setValue(Z, index / (WIDTH * HEIGHT));
    }

    @Override
    public BlockPos anchorPos(BlockState state, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        return pos.relative(facing.getClockWise(), 1 - state.getValue(X)).below(state.getValue(Props.ROW))
                .relative(facing, state.getValue(Z));
    }

    @Override
    public boolean hasSupport(Level level, BlockPos anchor, Direction facing) {
        return true;
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction direction,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return state;
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        double dx = 16 * state.getValue(X), dy = 16 * state.getValue(Props.ROW), dz = 16 * state.getValue(Z);
        var local = new double[body.length][];
        for (int i = 0; i < body.length; i++) {
            double[] b = body[i];
            local[i] = Shape.b(b[0] - dx, b[1] - dy, Math.max(0, b[2] - dz), b[3] - dx, b[4] - dy, Math.min(16, b[5] - dz));
        }
        return Shape.of(local, state.getValue(FACING), 0, 0);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = super.mirror(state, mirror);
        return mirror == Mirror.NONE ? out : out.setValue(X, WIDTH - 1 - state.getValue(X));
    }

    public static String model(String base, BlockState state) {
        return base + "_c" + state.getValue(X) + "_r" + state.getValue(Props.ROW) + "_z" + state.getValue(Z);
    }
}
