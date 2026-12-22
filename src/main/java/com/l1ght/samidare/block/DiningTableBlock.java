package com.l1ght.samidare.block;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class DiningTableBlock extends FacingBlock {
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    public DiningTableBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return GuardrailBlock.rotateArms(super.rotate(state, rotation), GuardrailBlock.ARMS, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return GuardrailBlock.mirrorFacingArms(state, mirror);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        GuardrailBlock.ARMS.values().forEach(builder::add);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        boolean matchesNeighbor = false;
        for (Direction side : SIDES) {
            BlockState neighbor = context.getLevel().getBlockState(context.getClickedPos().relative(side));
            if (!matchesNeighbor && neighbor.is(this)) {
                state = state.setValue(FACING, neighbor.getValue(FACING));
                matchesNeighbor = true;
            }
            state = connect(state, side, neighbor);
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return side.getAxis().isHorizontal() ? connect(state, side, neighbor) : state;
    }

    private BlockState connect(BlockState state, Direction side, BlockState neighbor) {
        return state.setValue(GuardrailBlock.ARMS.get(side), neighbor.is(this));
    }

    public static int mask(BlockState state) {
        Direction side = state.getValue(FACING);
        int mask = 0;
        for (int i = 0; i < 4; i++, side = side.getClockWise()) {
            if (state.getValue(GuardrailBlock.ARMS.get(side))) mask |= 1 << i;
        }
        return mask;
    }

    public static boolean middleSupport(int mask) {
        for (int corner = 0; corner < 4; corner++) {
            if ((mask & (1 << corner | 1 << ((corner + 3) % 4))) == 0) return false;
        }
        return true;
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        int mask = mask(state);
        var boxes = new ArrayList<double[]>();
        boxes.add(Shape.b((mask & 8) == 0 ? .3 : 0, 14.85, (mask & 1) == 0 ? .3 : 0,
                (mask & 2) == 0 ? 15.7 : 16, 16, (mask & 4) == 0 ? 15.7 : 16));
        for (int i = 0; i < 4; i++) {
            int edges = 1 << i | 1 << ((i + 3) % 4);
            if ((mask & edges) != 0) continue;
            boolean east = i == 1 || i == 2, south = i >= 2;
            double x = east ? 13.6 : 1, z = south ? 13.6 : 1;
            boxes.add(Shape.b(x, 0, z, x + 1.4, 14.85, z + 1.4));
        }
        if (middleSupport(mask)) {
            boxes.add(Shape.b(7.3, 0, 1, 8.7, 14.85, 2.4));
            boxes.add(Shape.b(7.3, 0, 13.6, 8.7, 14.85, 15));
            boxes.add(Shape.b(7.65, 3.28, 2.4, 8.35, 4.3, 13.6));
        }
        return Shape.of(boxes.toArray(double[][]::new), state.getValue(FACING), 0, 0);
    }
}
