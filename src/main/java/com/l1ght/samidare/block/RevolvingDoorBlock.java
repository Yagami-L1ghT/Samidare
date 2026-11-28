package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class RevolvingDoorBlock extends MultiBlock {
    public static final int SIZE = 3;
    public static final IntegerProperty X = IntegerProperty.create("model_x", 0, SIZE - 1);
    public static final IntegerProperty Z = IntegerProperty.create("model_z", 0, SIZE - 1);
    public static final IntegerProperty SPIN = IntegerProperty.create("spin", 0, 3);
    private static final double[][] BODY = {
            Shape.b(.5, 0, 12, 4, 44, 36), Shape.b(3, 0, 7, 8, 44, 12), Shape.b(3, 0, 36, 8, 44, 41),
            Shape.b(44, 0, 12, 47.5, 44, 36), Shape.b(40, 0, 7, 45, 44, 12), Shape.b(40, 0, 36, 45, 44, 41),
            Shape.b(22.8, 0, 22.8, 25.2, 44, 25.2), Shape.b(.5, 44, .5, 47.5, 47.4, 47.5)};

    public RevolvingDoorBlock(Properties properties) {
        super(properties, SIZE, SIZE);
        registerDefaultState(defaultBlockState().setValue(X, 0).setValue(Props.ROW, 0).setValue(Z, 0).setValue(SPIN, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, Props.ROW, X, Z, SPIN);
    }

    @Override
    public List<BlockPos> cells(Direction facing, BlockPos anchor) {
        var out = new ArrayList<BlockPos>(SIZE * SIZE * SIZE);
        for (int z = 0; z < SIZE; z++)
            for (int row = 0; row < SIZE; row++)
                for (int x = 0; x < SIZE; x++)
                    out.add(anchor.relative(facing.getClockWise(), x).above(row).relative(facing.getOpposite(), z));
        return out;
    }

    @Override
    public BlockState memberAt(BlockState state, int index) {
        return state.setValue(X, index % SIZE).setValue(Props.ROW, index / SIZE % SIZE).setValue(Z, index / (SIZE * SIZE));
    }

    @Override
    public BlockPos anchorPos(BlockState state, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        return pos.relative(facing.getCounterClockWise(), state.getValue(X)).below(state.getValue(Props.ROW))
                .relative(facing, state.getValue(Z));
    }

    @Override
    public boolean hasSupport(Level level, BlockPos anchor, Direction facing) {
        return true;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
            net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            int spin = (state.getValue(SPIN) + (player.isShiftKeyDown() ? 3 : 1)) % 4;
            setAll(level, state, pos, member -> member.setValue(SPIN, spin));
            level.playSound(null, pos, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, .4f, 1.4f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        double dx = 16 * state.getValue(X), dy = 16 * state.getValue(Props.ROW), dz = 16 * state.getValue(Z);
        var local = new ArrayList<double[]>();
        for (double[] b : BODY) {
            double x0 = Math.max(0, b[0] - dx), y0 = Math.max(0, b[1] - dy), z0 = Math.max(0, b[2] - dz);
            double x1 = Math.min(16, b[3] - dx), y1 = Math.min(16, b[4] - dy), z1 = Math.min(16, b[5] - dz);
            if (x1 > x0 && y1 > y0 && z1 > z0) local.add(Shape.b(x0, y0, z0, x1, y1, z1));
        }
        return Shape.of(local.toArray(double[][]::new), state.getValue(FACING), 0, 0);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = super.mirror(state, mirror);
        return mirror == Mirror.NONE ? out : out.setValue(X, SIZE - 1 - state.getValue(X));
    }

    public static String model(String base, BlockState state) {
        int x = state.getValue(X), z = state.getValue(Z);
        return base + "_c" + x + "_z" + z + (x == 1 && z == 1 ? "_s" + state.getValue(SPIN) : "") + "_r" + state.getValue(Props.ROW);
    }
}
