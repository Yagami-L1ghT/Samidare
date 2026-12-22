package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CabConsoleBlock extends FacingBlock {
    public static final BooleanProperty ASSEMBLED = BooleanProperty.create("assembled");
    private final boolean modern;

    public CabConsoleBlock(Properties properties, boolean modern) {
        super(properties, modern ? new double[][] {
                Shape.b(-5, -4, 2, -1, 10, 8), Shape.b(17, -4, 2, 21, 10, 8),
                Shape.b(-7, 9, 1, 23, 12, 11), Shape.b(-4, 12, 1, 19, 16, 6)
        } : new double[][] {
                Shape.b(-6, -4, 6, -1, 13, 11), Shape.b(17, -4, 6, 22, 13, 11),
                Shape.b(-7, 11, 6, 23, 14, 13), Shape.b(-4, 14, 6, 20, 17, 9)
        });
        this.modern = modern;
        registerDefaultState(defaultBlockState().setValue(ASSEMBLED, false));
    }

    public boolean modern() {
        return modern;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ASSEMBLED);
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        // The unrotated model faces the driver to its south, as in the train templates.
        return Shape.unclipped(boxes, state.getValue(FACING).getOpposite());
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        // Create updates neighbour shapes when restoring a carriage to world blocks.
        return level instanceof ServerLevel ? state.setValue(ASSEMBLED, false) : state;
    }
}
