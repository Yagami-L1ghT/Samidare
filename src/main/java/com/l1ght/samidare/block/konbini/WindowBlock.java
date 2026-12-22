package com.l1ght.samidare.block.konbini;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.block.Shape;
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

public class WindowBlock extends FacingBlock {
    public enum Corner implements Props.Named {
        STRAIGHT(0), FRONT_RIGHT(0), FRONT_LEFT(90), BACK_LEFT(180), BACK_RIGHT(270);

        private final int rotation;

        Corner(int rotation) {
            this.rotation = rotation;
        }

        public int rotation(Direction facing) {
            return (Shape.rotY(facing) + rotation) % 360;
        }

        boolean opensToward(Direction facing, Direction side) {
            int turn = (Shape.rotY(side) - rotation(facing) + 360) % 360;
            return this == STRAIGHT ? side.getAxis() != facing.getAxis() : turn == 0 || turn == 270;
        }
    }

    public static final EnumProperty<Corner> CORNER = EnumProperty.create("corner", Corner.class);
    private static final double[][] ELBOW = {
            Shape.b(0, 0, 6.4, 9.6, 16, 9.6),
            Shape.b(6.4, 0, 0, 9.6, 16, 6.4)
    };

    public WindowBlock(Properties p) {
        super(p, Shape.b(0, 0, 6.5, 16, 16, 9.6));
        registerDefaultState(defaultBlockState().setValue(Props.SILL, true).setValue(Props.HEAD, true)
                .setValue(Props.RIGHT, true).setValue(CORNER, Corner.STRAIGHT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(Props.SILL, Props.HEAD, Props.RIGHT, CORNER);
    }

    private boolean pane(BlockState state, Direction facing) {
        return state.is(this) && state.getValue(FACING) == facing;
    }

    private Corner corner(BlockGetter level, BlockPos pos, Direction facing) {
        Direction right = facing.getCounterClockWise();
        boolean rightArm = pane(level.getBlockState(pos.relative(right)), facing);
        boolean leftArm = pane(level.getBlockState(pos.relative(right.getOpposite())), facing);
        if (rightArm == leftArm) return Corner.STRAIGHT;
        boolean front = paneAcross(level.getBlockState(pos.relative(facing)), facing);
        boolean back = paneAcross(level.getBlockState(pos.relative(facing.getOpposite())), facing);
        if (front == back) return Corner.STRAIGHT;
        if (front) {
            return rightArm ? Corner.FRONT_RIGHT : Corner.FRONT_LEFT;
        }
        return rightArm ? Corner.BACK_RIGHT : Corner.BACK_LEFT;
    }

    private boolean paneAcross(BlockState neighbor, Direction facing) {
        return neighbor.is(this) && neighbor.getValue(FACING).getAxis() != facing.getAxis();
    }

    private boolean stacks(BlockGetter level, BlockPos pos, Direction facing, Corner corner) {
        return pane(level.getBlockState(pos), facing) && corner(level, pos, facing) == corner;
    }

    private BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        Corner corner = corner(level, pos, facing);
        Direction right = facing.getCounterClockWise();
        BlockState neighbor = level.getBlockState(pos.relative(right));
        boolean joined = neighbor.is(this) && (neighbor.getValue(CORNER) == Corner.STRAIGHT
                ? pane(neighbor, facing)
                : neighbor.getValue(CORNER).opensToward(neighbor.getValue(FACING), right.getOpposite()));
        return state.setValue(CORNER, corner).setValue(Props.SILL, !stacks(level, pos.below(), facing, corner))
                .setValue(Props.HEAD, !stacks(level, pos.above(), facing, corner)).setValue(Props.RIGHT, !joined);
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        Corner corner = state.getValue(CORNER);
        if (corner == Corner.STRAIGHT) return super.computeShape(state);
        int rotation = corner.rotation(state.getValue(FACING));
        return Shape.of(ELBOW, Direction.from2DDataValue(rotation / 90 + 2), 0, 0);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return connect(super.getStateForPlacement(c), c.getLevel(), c.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState s, net.minecraft.world.level.LevelReader l,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos p, net.minecraft.core.Direction d,
            BlockPos np, BlockState n, net.minecraft.util.RandomSource random) {
        return connect(s, l, p);
    }
}
