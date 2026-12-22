package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RedRailBlock extends OffsetRailBlock {
    public enum Part { STRAIGHT, LEFT, RIGHT }
    private static final double[][] STRAIGHT = build(Part.STRAIGHT);
    private static final double[][] LEFT = build(Part.LEFT);
    private static final double[][] RIGHT = build(Part.RIGHT);
    private static final double[][] POST = {Shape.b(7.11, 0, 1.53, 8.89, 13.05, 2.97)};
    private static final double[][] JOIN_EAST = joinedBoxes(true);
    private static final double[][] JOIN_WEST = joinedBoxes(false);
    private final Part part;

    public RedRailBlock(Properties properties, Part part) {
        super(properties);
        this.part = part;
        registerDefaultState(defaultBlockState().setValue(Props.CONN6, Props.Conn.SINGLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Props.CONN6);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (part == Part.STRAIGHT) {
            state = EdgePlacement.extend(context, state,
                    (neighbor, side) -> neighbor.getBlock() instanceof RedRailBlock rail
                            && rail.opensToward(neighbor.getValue(FACING), side),
                    neighbor -> defaultBlockState().setValue(FACING, neighbor.getValue(FACING))
                            .setValue(Props.OFFSET, neighbor.getValue(Props.OFFSET)));
        }
        return connect(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return side.getAxis().isHorizontal() ? connect(state, level, pos) : state;
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        BlockState out = super.mirror(state, mirror);
        if (mirror == net.minecraft.world.level.block.Mirror.NONE) return out;
        return out.setValue(Props.CONN6, switch (state.getValue(Props.CONN6)) {
            case INNER -> Props.Conn.INNER_FLIP;
            case INNER_FLIP -> Props.Conn.INNER;
            case OUTER -> Props.Conn.OUTER_FLIP;
            case OUTER_FLIP -> Props.Conn.OUTER;
            case LEFT -> Props.Conn.RIGHT;
            case RIGHT -> Props.Conn.LEFT;
            default -> state.getValue(Props.CONN6);
        });
    }

    private BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        if (part != Part.STRAIGHT) return state.setValue(Props.CONN6, Props.Conn.SINGLE);
        Direction facing = state.getValue(FACING);
        Props.Offset offset = state.getValue(Props.OFFSET);
        for (Direction side : List.of(facing.getOpposite(), facing)) {
            BlockState next = level.getBlockState(pos.relative(side));
            if (next.getBlock() instanceof RedRailBlock rail && next.getValue(Props.OFFSET) == offset) {
                Direction other = next.getValue(FACING);
                if (other.getAxis() == facing.getAxis() || !rail.opensToward(other, side.getOpposite())) continue;
                boolean flipped = other == facing.getClockWise();
                Direction main = flipped ? facing.getCounterClockWise() : facing.getClockWise();
                if (side == facing) main = main.getOpposite();
                if (hasStraightArm(level.getBlockState(pos.relative(main)), facing, main.getOpposite(), offset)) {
                    Props.Conn corner = side == facing
                            ? (flipped ? Props.Conn.INNER_FLIP : Props.Conn.INNER)
                            : (flipped ? Props.Conn.OUTER_FLIP : Props.Conn.OUTER);
                    return state.setValue(Props.CONN6, corner);
                }
            }
        }
        Direction east = facing.getClockWise(), west = east.getOpposite();
        boolean joinsEast = hasLineNeighbor(level.getBlockState(pos.relative(east)), facing, west, offset);
        boolean joinsWest = hasLineNeighbor(level.getBlockState(pos.relative(west)), facing, east, offset);
        return state.setValue(Props.CONN6, Props.Conn.of(joinsEast, joinsWest));
    }

    private static boolean hasLineNeighbor(BlockState neighbor, Direction facing, Direction towardThis,
            Props.Offset offset) {
        if (hasStraightArm(neighbor, facing, towardThis, offset)) return true;
        if (!(neighbor.getBlock() instanceof RedRailBlock rail) || neighbor.getValue(Props.OFFSET) != offset)
            return false;
        Props.Conn shape = rail.shape(neighbor);
        if (shape.linear()) return false;
        Direction neighborFacing = neighbor.getValue(FACING);
        return towardThis == (shape.outer() ? neighborFacing.getOpposite() : neighborFacing);
    }

    private boolean opensToward(Direction facing, Direction side) {
        return switch (part) {
            case STRAIGHT -> true;
            case LEFT -> side == facing.getClockWise();
            case RIGHT -> side == facing.getCounterClockWise();
        };
    }

    private static boolean hasStraightArm(BlockState neighbor, Direction facing, Direction towardCorner,
            Props.Offset offset) {
        if (!(neighbor.getBlock() instanceof OffsetRailBlock) || neighbor.getValue(Props.OFFSET) != offset
                || neighbor.getValue(FACING) != facing) return false;
        if (neighbor.getBlock() instanceof RedRailBlock rail) return rail.opensToward(facing, towardCorner);
        return neighbor.getBlock() instanceof RampRailBlock && RampRailBlock.connectsFlat(neighbor, towardCorner);
    }

    @Override
    protected BlockState updateOffset(BlockState state, Level level, BlockPos pos) {
        return connect(state, level, pos);
    }

    public String modelName(BlockState state) {
        Props.Conn shape = shape(state);
        Props.Offset offset = state.getValue(Props.OFFSET);
        if (!shape.linear()) {
            boolean outer = shape.outer() != (offset == Props.Offset.RIGHT);
            String name = outer ? "rail_red_corner_outer" : "rail_red_corner_inner";
            return offset == Props.Offset.CENTER ? offsetModel(name, offset) : name;
        }
        String name = switch (part) {
            case STRAIGHT -> switch (shape) {
                case SINGLE -> "rail_red_post";
                case LEFT -> "rail_red_straight_join_w";
                case RIGHT -> "rail_red_straight_join_e";
                default -> "rail_red_straight";
            };
            case LEFT -> "rail_red_end_left";
            case RIGHT -> "rail_red_end_right";
        };
        return offsetModel(name, offset);
    }

    private Props.Conn shape(BlockState state) {
        return part == Part.STRAIGHT ? state.getValue(Props.CONN6) : Props.Conn.SINGLE;
    }

    private Direction cornerFacing(BlockState state) {
        Direction facing = state.getValue(FACING);
        return shape(state).flip() ? facing.getClockWise() : facing;
    }

    public int modelRotation(BlockState state) {
        return Shape.rotY(modelFacing(state));
    }

    private Direction modelFacing(BlockState state) {
        Direction base = cornerFacing(state);
        return !shape(state).linear() && state.getValue(Props.OFFSET) == Props.Offset.RIGHT
                ? base.getOpposite() : base;
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        Props.Conn shape = shape(state);
        Props.Offset offset = state.getValue(Props.OFFSET);
        Direction facing = modelFacing(state);
        if (!shape.linear()) {
            boolean outer = shape.outer() != (offset == Props.Offset.RIGHT);
            double move = offset == Props.Offset.CENTER ? offset(offset) : 0;
            return Shape.unclipped(cornerBoxes(outer, move), facing);
        }
        double[][] boxes = switch (part) {
            case STRAIGHT -> switch (shape) {
                case SINGLE -> POST;
                case LEFT -> JOIN_WEST;
                case RIGHT -> JOIN_EAST;
                default -> STRAIGHT;
            };
            case LEFT -> LEFT;
            case RIGHT -> RIGHT;
        };
        return shift(Shape.unclipped(boxes, facing), facing, offset);
    }

    private static double[][] joinedBoxes(boolean east) {
        double[][] boxes = STRAIGHT.clone();
        for (int i = 3; i < boxes.length; i++) {
            boxes[i] = boxes[i].clone();
            boxes[i][east ? 0 : 3] = east ? 7.66 : 8.34;
        }
        return boxes;
    }

    private static double[][] cornerBoxes(boolean outer, double move) {
        var boxes = new ArrayList<double[]>();
        double post = (outer ? 3.1287 : 1.8107) + move;
        boxes.add(Shape.b(post - 1.14, 0, post - 1.14, post + 1.14, .18, post + 1.14));
        boxes.add(Shape.b(post - .665, .18, post - .665, post + .665, .53, post + .665));
        boxes.add(Shape.b(post - .481, .53, post - .481, post + .481, 11.55, post + .481));
        for (int height : new int[]{6, 12}) {
            double radius = height == 12 ? .45 : .34;
            double rail = 2.25 + move;
            double bend = (outer ? 4.55 : 1.15) + move;
            double start = outer ? bend : 0, end = outer ? 16 : bend;
            double bottom = height - radius, top = height + radius;
            boxes.add(Shape.b(start, bottom, rail - radius, end, top, rail + radius));
            boxes.add(Shape.b(rail - radius, bottom, start, rail + radius, top, end));
            double low = outer ? rail - .18 : bend - .15;
            double high = outer ? bend + .24 : rail + .12;
            boxes.add(Shape.b(low, bottom, low, high, top, high));
        }
        return boxes.toArray(double[][]::new);
    }

    private static double[][] build(Part part) {
        List<double[]> boxes = new ArrayList<>();
        double foot = part == Part.LEFT ? 3 : part == Part.RIGHT ? 13 : 8;
        double postTop = part == Part.STRAIGHT ? 11.55 : 8.55;
        boxes.add(Shape.b(foot - .89, 0, 1.53, foot + .89, .18, 2.97));
        boxes.add(Shape.b(foot - .47, .18, 1.78, foot + .47, .53, 2.72));
        boxes.add(Shape.b(foot - .34, .53, 1.91, foot + .34, postTop, 2.59));
        switch (part) {
            case STRAIGHT -> {
                pipe(boxes, 0, 16, 12, .45);
                pipe(boxes, 0, 16, 6, .34);
            }
            case LEFT -> {
                pipe(boxes, 6, 16, 12, .45);
                pipe(boxes, 3, 16, 6, .34);
                slant(boxes, 1.75736, 6, 6, 12, .45, 45, 2);
                collar(boxes, foot, 9, .57, .45);
            }
            case RIGHT -> {
                pipe(boxes, 0, 10, 12, .45);
                pipe(boxes, 0, 13, 6, .34);
                slant(boxes, 10, 14.24264, 10, 12, .45, -45, 2);
                collar(boxes, foot, 9, .57, .45);
            }
        }
        return boxes.toArray(double[][]::new);
    }

    private static void collar(List<double[]> boxes, double x, double y, double radius, double halfWidth) {
        boxes.add(Shape.b(x-halfWidth, y-radius, 2.25-radius, x+halfWidth, y+radius, 2.25+radius));
    }

    static void pipe(List<double[]> boxes, double from, double to, double y, double radius) {
        boxes.add(Shape.b(from, y-radius, 2.25-radius, to, y+radius, 2.25+radius));
    }

    static void slant(List<double[]> boxes, double from, double to, double pivotX, double pivotY,
            double radius, double angle, int segments) {
        double sin = Math.sin(Math.toRadians(angle)), cos = Math.cos(Math.toRadians(angle));
        for (int index = 0; index < segments; index++) {
            double start = from + (to - from) * index / segments - pivotX;
            double end = from + (to - from) * (index + 1) / segments - pivotX;
            double x = pivotX + (start + end) * cos / 2;
            double y = pivotY + (start + end) * sin / 2;
            double halfX = (end - start) * cos / 2 + radius * Math.abs(sin);
            double halfY = radius * cos + (end - start) * Math.abs(sin) / 2;
            boxes.add(Shape.b(x-halfX, y-halfY, 2.25-radius, x+halfX, y+halfY, 2.25+radius));
        }
    }
}
