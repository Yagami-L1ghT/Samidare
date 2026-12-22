package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.SamidareContent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SeawallFenceBlock extends OffsetRailBlock implements com.l1ght.samidare.port.Removal {
    public enum Form implements Props.Named {
        SINGLE, END_E, END_W, STRAIGHT, SLOPE_E, SLOPE_W, CORNER_EN, CORNER_ES, CORNER_WN, CORNER_WS;

        boolean slope() { return this == SLOPE_E || this == SLOPE_W; }
        boolean corner() { return ordinal() >= CORNER_EN.ordinal(); }
    }

    public static final EnumProperty<Form> FORM = EnumProperty.create("form", Form.class);
    public static final EnumProperty<Props.Offset> CROSS = EnumProperty.create("cross", Props.Offset.class);

    public SeawallFenceBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(Props.OFFSET, Props.Offset.RIGHT)
                .setValue(FORM, Form.SINGLE).setValue(CROSS, Props.Offset.CENTER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FORM, CROSS);
    }

    public static String model(BlockState state) {
        Form form = state.getValue(FORM);
        return "seawall_pipe_fence_" + form.getSerializedName() + "_" + state.getValue(Props.OFFSET).getSerializedName()
                + (form.corner() ? "_" + state.getValue(CROSS).getSerializedName()
                        : form == Form.SINGLE ? "_post_only" : "");
    }

    private static double lat(Props.Offset offset) {
        return switch (offset) {
            case LEFT -> 3;
            case CENTER -> 8;
            case RIGHT -> 13;
        };
    }

    private static Props.Offset at(double lat) {
        return lat < 5 ? Props.Offset.LEFT : lat < 11 ? Props.Offset.CENTER : Props.Offset.RIGHT;
    }

    private static double world(BlockState state) {
        double lat = lat(state.getValue(Props.OFFSET));
        return state.getValue(FACING).getAxisDirection() == Direction.AxisDirection.NEGATIVE ? lat : 16 - lat;
    }

    private static Direction descent(BlockState state) {
        Direction facing = state.getValue(FACING);
        return state.getValue(FORM) == Form.SLOPE_E ? facing.getClockWise() : facing.getCounterClockWise();
    }

    private static Direction cornerSide(BlockState state) {
        Form form = state.getValue(FORM);
        Direction facing = state.getValue(FACING);
        return form == Form.CORNER_EN || form == Form.CORNER_WN ? facing : facing.getOpposite();
    }

    private static Direction stairs(BlockState below) {
        if (below.getBlock() instanceof StairBlock && below.getValue(StairBlock.HALF) == Half.BOTTOM)
            return below.getValue(StairBlock.FACING).getOpposite();
        if (below.is(SamidareContent.BLOCKS_BY_ID.get("seawall_side_stairs").get()))
            return below.getValue(FACING).getClockWise();
        return null;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context).setValue(Props.OFFSET, Props.Offset.LEFT);
        BlockPos pos = context.getClickedPos();
        BlockGetter level = context.getLevel();
        Direction descent = stairs(level.getBlockState(pos.below()));
        if (descent != null && descent.getAxis() == state.getValue(FACING).getAxis())
            state = state.setValue(FACING, state.getValue(FACING).getClockWise());
        BlockState initial = state;
        state = EdgePlacement.extend(context, initial, (neighbor, side) -> neighbor.is(this)
                        && (descent == null || descent.getAxis() == side.getAxis()),
                neighbor -> initial.setValue(FACING, neighbor.getValue(FACING))
                        .setValue(Props.OFFSET, neighbor.getValue(Props.OFFSET)));
        return layout(state, level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        if (side == Direction.UP) return state;
        BlockState next = layout(state, level, pos);
        if (next.getValue(FORM).slope() != state.getValue(FORM).slope()) refresh(level, pos, ticks);
        return next;
    }

    @Override
    protected BlockState updateOffset(BlockState state, Level level, BlockPos pos) {
        refresh(level, pos);
        return layout(state, level, pos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!level.isClientSide() && !old.is(this)) refresh(level, pos);
    }

    @Override
    public void samidare$removed(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!level.isClientSide() && !next.is(this)) refresh(level, pos);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState next = layout(state, level, pos);
        if (next != state) level.setBlock(pos, next, UPDATE_ALL);
    }

    private void refresh(LevelAccessor level, BlockPos pos) { refresh(level, pos, level); }
    private void refresh(net.minecraft.world.level.LevelReader level, BlockPos pos, net.minecraft.world.level.ScheduledTickAccess ticks) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (BlockPos target : new BlockPos[]{pos.relative(side).above(), pos.relative(side).below()}) {
                if (level.getBlockState(target).is(this)) ticks.scheduleTick(target, this, 1);
            }
        }
    }

    private BlockState layout(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING), east = facing.getClockWise(), west = facing.getCounterClockWise();
        Direction down = stairs(level.getBlockState(pos.below()));
        if (down == east || down == west)
            return state.setValue(FORM, down == east ? Form.SLOPE_E : Form.SLOPE_W).setValue(CROSS, Props.Offset.CENTER);
        boolean e = linked(state, level, pos, east), w = linked(state, level, pos, west);
        if (e != w) {
            for (Direction side : new Direction[]{facing, facing.getOpposite()}) {
                BlockState cross = level.getBlockState(pos.relative(side));
                if (cross.is(this) && cross.getValue(FACING).getAxis() != facing.getAxis() && !cross.getValue(FORM).slope()) {
                    double l = world(cross);
                    double x = east.getAxisDirection() == Direction.AxisDirection.POSITIVE ? l : 16 - l;
                    Form form = e ? side == facing ? Form.CORNER_EN : Form.CORNER_ES
                            : side == facing ? Form.CORNER_WN : Form.CORNER_WS;
                    return state.setValue(FORM, form).setValue(CROSS, at(x));
                }
            }
        }
        Form form = e && w ? Form.STRAIGHT : e ? Form.END_E : w ? Form.END_W : Form.SINGLE;
        return state.setValue(FORM, form).setValue(CROSS, Props.Offset.CENTER);
    }

    private boolean linked(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        Direction.Axis axis = state.getValue(FACING).getAxis();
        double mine = world(state);
        BlockState next = level.getBlockState(pos.relative(side));
        if (next.is(this)) {
            if (next.getValue(FACING).getAxis() != axis)
                return next.getValue(FORM).corner() && cornerSide(next) == side.getOpposite();
            return world(next) == mine && (!next.getValue(FORM).slope() || descent(next) == side);
        }
        BlockState upper = level.getBlockState(pos.relative(side).above());
        return upper.is(this) && upper.getValue(FACING).getAxis() == axis && upper.getValue(FORM).slope()
                && world(upper) == mine && descent(upper) == side.getOpposite();
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        Form form = state.getValue(FORM);
        double z = lat(state.getValue(Props.OFFSET));
        List<double[]> boxes = new ArrayList<>();
        if (form.slope()) {
            boxes.add(Shape.b(7.2, 0, z - .8, 8.8, 6.6, z + .8));
            for (int i = 0; i < 4; i++)
                boxes.add(Shape.b(4 * i, Math.max(0, 2.9 - 4 * i), z - .6, 4 * i + 4, 14.6 - 4 * i, z + .6));
            if (form == Form.SLOPE_W) for (double[] box : boxes) {
                double min = box[0];
                box[0] = 16 - box[3];
                box[3] = 16 - min;
            }
        } else if (form.corner()) {
            double x = lat(state.getValue(CROSS));
            boolean east = form == Form.CORNER_EN || form == Form.CORNER_ES;
            boolean north = form == Form.CORNER_EN || form == Form.CORNER_WN;
            post(boxes, x, z);
            boxes.add(Shape.b(east ? x : 0, 6.9, z - .6, east ? 16 : x, 14.6, z + .6));
            boxes.add(Shape.b(x - .6, 6.9, north ? 0 : z, x + .6, 14.6, north ? z : 16));
        } else {
            switch (form) {
                case SINGLE -> post(boxes, 8, z);
                case END_E -> { post(boxes, 2, z); rail(boxes, 2, 16, z); }
                case END_W -> { post(boxes, 14, z); rail(boxes, 0, 14, z); }
                default -> { post(boxes, 8, z); rail(boxes, 0, 16, z); }
            }
        }
        return Shape.unclipped(boxes.toArray(double[][]::new), state.getValue(FACING));
    }

    private static void post(List<double[]> boxes, double x, double z) {
        boxes.add(Shape.b(x - 1.3, 0, z - 1.3, x + 1.3, 15, z + 1.3));
    }

    private static void rail(List<double[]> boxes, double x0, double x1, double z) {
        boxes.add(Shape.b(x0, 6.9, z - .6, x1, 14.6, z + .6));
    }
}
