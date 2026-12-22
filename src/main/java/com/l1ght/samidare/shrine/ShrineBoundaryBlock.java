package com.l1ght.samidare.shrine;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.GuardrailBlock;
import com.l1ght.samidare.block.Shape;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A tiled wall course: keep the coping at the top and the stone footing at the ground. */
public class ShrineBoundaryBlock extends FacingBlock {
    public enum Form { STRAIGHT, CORNER, POST }

    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    private final Form form;

    public ShrineBoundaryBlock(Properties properties, Form form) {
        super(properties);
        this.form = form;
        registerDefaultState(defaultBlockState().setValue(UP, false).setValue(DOWN, false));
    }

    @Override
    protected MapCodec<? extends ShrineBoundaryBlock> codec() {
        return simpleCodec(properties -> new ShrineBoundaryBlock(properties, form));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UP, DOWN);
    }

    public static String courseSuffix(BlockState state) {
        return courseSuffix(state.getValue(UP), state.getValue(DOWN));
    }

    public static String courseSuffix(boolean up, boolean down) {
        return up ? down ? "_middle" : "_base" : down ? "_top" : "";
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        Direction clickedFace = context.getClickedFace();
        BlockPos pos = context.getClickedPos();
        if (form != Form.POST) {
            Direction preferred = clickedFace == Direction.DOWN ? Direction.UP : Direction.DOWN;
            BlockState course = context.getLevel().getBlockState(pos.relative(preferred));
            if (!course.is(this)) course = context.getLevel().getBlockState(pos.relative(preferred.getOpposite()));
            if (course.is(this)) state = state.setValue(FACING, course.getValue(FACING));
            else if (form == Form.STRAIGHT) state = alignWall(state, context, pos);
            else if (form == Form.CORNER) state = alignCorner(state, context, pos);
        }
        return connect(state, context.getLevel(), pos);
    }

    private BlockState alignCorner(BlockState origin, BlockPlaceContext context, BlockPos pos) {
        Direction clicked = context.getClickedFace().getOpposite();
        var facing = origin.getValue(FACING);
        var selected = origin;
        int best = -1;
        for (int turn = 0; turn < 4; turn++, facing = facing.getClockWise()) {
            var state = origin.setValue(FACING, facing);
            int score = 0;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (wallEnd(state, side) && canJoin(context.getLevel(), pos, side)) score += side == clicked ? 4 : 1;
            }
            if (score > best) {
                best = score;
                selected = state;
            }
        }
        return selected;
    }

    private BlockState alignWall(BlockState state, BlockPlaceContext context, BlockPos pos) {
        Direction clicked = context.getClickedFace().getOpposite();
        if (clicked.getAxis().isHorizontal() && canJoin(context.getLevel(), pos, clicked)) {
            return state.setValue(FACING, clicked.getClockWise());
        }
        Direction front = state.getValue(FACING);
        if (!canJoin(context.getLevel(), pos, front.getClockWise())
                && !canJoin(context.getLevel(), pos, front.getCounterClockWise())
                && (canJoin(context.getLevel(), pos, front) || canJoin(context.getLevel(), pos, front.getOpposite()))) {
            return state.setValue(FACING, front.getClockWise());
        }
        return state;
    }

    private static boolean canJoin(LevelReader level, BlockPos pos, Direction side) {
        BlockPos adjacent = pos.relative(side);
        if (!level.hasChunkAt(adjacent)) return false;
        BlockState neighbor = level.getBlockState(adjacent);
        return neighbor.getBlock() instanceof ShrineBoundaryBlock wall
                && (wall.form == Form.POST || wall.wallEnd(neighbor, side.getOpposite()));
    }

    public BlockState connect(BlockState state, LevelReader level, BlockPos pos) {
        state = connectSide(state, Direction.UP, level.getBlockState(pos.above()));
        state = connectSide(state, Direction.DOWN, level.getBlockState(pos.below()));
        if (form == Form.POST) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos adjacent = pos.relative(side);
                if (level.hasChunkAt(adjacent)) state = connectSide(state, side, level.getBlockState(adjacent));
            }
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return level.hasChunkAt(neighborPos) ? connectSide(state, side, neighbor) : state;
    }

    private BlockState connectSide(BlockState state, Direction side, BlockState neighbor) {
        if (side.getAxis().isVertical()) {
            return state.setValue(side == Direction.UP ? UP : DOWN, stacksWith(state, neighbor));
        }
        if (form != Form.POST) return state;
        boolean connected = neighbor.getBlock() instanceof ShrineBoundaryBlock boundary
                && boundary.wallEnd(neighbor, side.getOpposite());
        return state.setValue(GuardrailBlock.ARMS.get(side), connected);
    }

    private boolean stacksWith(BlockState state, BlockState neighbor) {
        if (!neighbor.is(this)) return false;
        return switch (form) {
            case STRAIGHT -> state.getValue(FACING).getAxis() == neighbor.getValue(FACING).getAxis();
            case CORNER -> state.getValue(FACING) == neighbor.getValue(FACING);
            case POST -> true;
        };
    }

    private boolean wallEnd(BlockState state, Direction side) {
        Direction facing = state.getValue(FACING);
        return switch (form) {
            case STRAIGHT -> side.getAxis() != facing.getAxis();
            // With the source model facing north its two branches face west and south.
            case CORNER -> side == facing.getCounterClockWise() || side == facing.getOpposite();
            case POST -> false;
        };
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (form == Form.CORNER && mirror != Mirror.NONE) {
            return state.setValue(FACING, mirror.mirror(state.getValue(FACING).getCounterClockWise()).getOpposite());
        }
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        boolean up = state.getValue(UP), down = state.getValue(DOWN);
        Direction facing = state.getValue(FACING);
        if (form == Form.STRAIGHT) return wallShape(facing, up, down, false);

        var boxes = new ArrayList<double[]>(5);
        if (!down) boxes.add(Shape.b(4.15, 0, 4.15, 11.85, 3.48, 11.85));
        boxes.add(Shape.b(4.65, down ? 0 : 3.48, 4.65, 11.35, up ? 16 : 12.47, 11.35));
        if (!up) {
            boxes.add(Shape.b(3.77, 12.47, 3.77, 12.23, 13.52, 12.23));
            boxes.add(Shape.b(4.67, 13.52, 4.67, 11.33, 14.28, 11.33));
            boxes.add(Shape.b(5.82, 14.28, 5.82, 10.18, 15.2, 10.18));
        }
        VoxelShape result = Shape.clipped(boxes.toArray(double[][]::new), Direction.NORTH, 0, 0, 0);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            boolean arm = form == Form.CORNER ? wallEnd(state, side) : state.getValue(GuardrailBlock.ARMS.get(side));
            if (arm) result = Shapes.or(result, wallShape(side.getClockWise(), up, down, true));
        }
        return result.optimize();
    }

    private static VoxelShape wallShape(Direction facing, boolean up, boolean down, boolean pierArm) {
        double footing = pierArm ? 4.15 : 16, wall = pierArm ? 4.65 : 16, tile = pierArm ? 5.82 : 16;
        var boxes = new ArrayList<double[]>(5);
        if (!down) boxes.add(Shape.b(0, 0, 4.65, footing, 3.48, 11.35));
        boxes.add(Shape.b(0, down ? 0 : 3.48, 5.21, wall, up ? 16 : 11.81, 10.79));
        if (!up) {
            boxes.add(Shape.b(0, 11.81, 4.67, wall, 12.64, 11.33));
            boxes.add(Shape.b(0, 12.64, 3.85, tile, 14.2, 12.15));
            boxes.add(Shape.b(0, 14, 7.27, tile, 15.2, 8.73));
        }
        return Shape.clipped(boxes.toArray(double[][]::new), facing, 0, 0, 0);
    }

    public static final class Post extends ShrineBoundaryBlock {
        public Post(Properties properties) {
            super(properties, Form.POST);
            BlockState state = defaultBlockState();
            for (BooleanProperty arm : GuardrailBlock.ARMS.values()) state = state.setValue(arm, false);
            registerDefaultState(state);
        }

        @Override
        protected MapCodec<Post> codec() {
            return simpleCodec(Post::new);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            GuardrailBlock.ARMS.values().forEach(builder::add);
        }

        @Override
        protected BlockState rotate(BlockState state, Rotation rotation) {
            return GuardrailBlock.rotateArms(super.rotate(state, rotation), GuardrailBlock.ARMS, rotation);
        }

        @Override
        protected BlockState mirror(BlockState state, Mirror mirror) {
            // The column is symmetrical; its arm directions are in world coordinates.
            return GuardrailBlock.mirrorArms(state.setValue(FACING, mirror.mirror(state.getValue(FACING))),
                    GuardrailBlock.ARMS, mirror);
        }
    }
}
