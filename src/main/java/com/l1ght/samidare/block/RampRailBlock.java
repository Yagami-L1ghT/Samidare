package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class RampRailBlock extends OffsetRailBlock implements com.l1ght.samidare.port.Removal {
    public enum Part implements Props.Named { BOTTOM, MIDDLE, TOP }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final BooleanProperty MIRROR = BooleanProperty.create("mirror");
    private final Map<BlockState, VoxelShape> outlines = new ConcurrentHashMap<>();

    public RampRailBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PART, Part.MIDDLE).setValue(MIRROR, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART, MIRROR);
    }

    public static String modelName(BlockState state) {
        Part part = state.getValue(PART);
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath()
                + (part == Part.MIDDLE ? "" : "_" + part.getSerializedName())
                + (state.getValue(MIRROR) ? "_mirror" : "");
    }

    static boolean connectsFlat(BlockState state, Direction side) {
        Direction climb = state.getValue(MIRROR) ? state.getValue(FACING).getCounterClockWise()
                : state.getValue(FACING).getClockWise();
        return switch (state.getValue(PART)) {
            case BOTTOM -> side == climb.getOpposite();
            case TOP -> side == climb;
            case MIDDLE -> false;
        };
    }

    @Override
    protected BlockState updateOffset(BlockState state, Level level, BlockPos pos) {
        refreshLower(level, pos, state.getValue(FACING));
        return layout(state, level, pos);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return layout(super.getStateForPlacement(context), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        if (side == Direction.DOWN || side.getAxis().isHorizontal()) ticks.scheduleTick(pos, this, 1);
        return state;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!level.isClientSide() && (!old.is(this) || old.getValue(FACING) != state.getValue(FACING))) {
            level.scheduleTick(pos, this, 1);
            refreshLower(level, pos, state.getValue(FACING));
            if (old.is(this)) refreshLower(level, pos, old.getValue(FACING));
        }
    }

    @Override
    public void samidare$removed(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!level.isClientSide() && !next.is(this)) refreshLower(level, pos, state.getValue(FACING));
    }

    private void refreshLower(Level level, BlockPos pos, Direction facing) {
        Direction side = facing.getClockWise();
        for (Direction offset : List.of(side, side.getOpposite())) {
            BlockPos lower = pos.below().relative(offset);
            if (level.hasChunkAt(lower) && level.getBlockState(lower).is(this)) level.scheduleTick(lower, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState resolved = layout(state, level, pos);
        if (resolved != state) {
            level.setBlock(pos, resolved, UPDATE_CLIENTS);
            if (resolved.getValue(MIRROR) != state.getValue(MIRROR)
                    || (resolved.getValue(PART) == Part.BOTTOM) != (state.getValue(PART) == Part.BOTTOM)) {
                refreshLower(level, pos, state.getValue(FACING));
            }
        }
    }

    private BlockState layout(BlockState state, LevelAccessor level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        Direction right = facing.getClockWise();
        Direction left = right.getOpposite();
        Direction climb = stairs(level.getBlockState(pos.below()));
        boolean onStairs = climb == right || climb == left;
        if (!onStairs) {
            Direction first = state.getValue(MIRROR) ? left : right;
            Direction second = first.getOpposite();
            BlockPos firstStair = pos.relative(first);
            BlockPos secondStair = pos.relative(second);
            climb = first;
            if ((!level.hasChunkAt(firstStair) || stairs(level.getBlockState(firstStair)) != first)
                    && level.hasChunkAt(secondStair) && stairs(level.getBlockState(secondStair)) == second) {
                climb = second;
            }
        }
        Part part = Part.BOTTOM;
        if (onStairs) {
            BlockPos upper = pos.relative(climb).above();
            part = Part.TOP;
            if (level.hasChunkAt(upper)) {
                BlockState next = level.getBlockState(upper);
                if (next.is(this) && next.getValue(FACING) == facing
                        && next.getValue(Props.OFFSET) == state.getValue(Props.OFFSET)
                        && stairs(level.getBlockState(upper.below())) == climb) {
                    part = Part.MIDDLE;
                }
            } else if (state.getValue(PART) == Part.MIDDLE) {
                part = Part.MIDDLE;
            }
        }
        return state.setValue(PART, part).setValue(MIRROR, climb == left);
    }

    private static Direction stairs(BlockState state) {
        return state.getBlock() instanceof StairBlock && state.getValue(BlockStateProperties.HALF) == Half.BOTTOM
                ? state.getValue(StairBlock.FACING) : null;
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        return railShape(state, 5);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return outlines.computeIfAbsent(state, key -> railShape(key, 4));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return super.getShape(state, level, pos, context);
    }

    private static VoxelShape railShape(BlockState state, int slopeSegments) {
        double[][] boxes = profile(state.getValue(PART), slopeSegments);
        if (state.getValue(MIRROR)) {
            for (double[] box : boxes) {
                double minX = box[0];
                box[0] = 16 - box[3];
                box[3] = 16 - minX;
            }
        }
        Direction facing = state.getValue(FACING);
        return shift(Shape.unclipped(boxes, facing), facing, state.getValue(Props.OFFSET));
    }

    private static double[][] profile(Part part, int slopeSegments) {
        var boxes = new ArrayList<double[]>();
        boxes.add(Shape.b(11.11, 0, 1.53, 12.89, .18, 2.97));
        boxes.add(Shape.b(11.53, .18, 1.78, 12.47, .53, 2.72));
        boxes.add(Shape.b(11.66, .53, 1.91, 12.34, part == Part.TOP ? 11.6 : 15.414, 2.59));
        for (int height : new int[]{6, 12}) {
            double radius = height == 12 ? .45 : .34;
            switch (part) {
                case MIDDLE -> RedRailBlock.slant(boxes, -3.3137, 19.3137, 8, height, radius, 45, slopeSegments);
                case BOTTOM -> {
                    RedRailBlock.pipe(boxes, 0, 7.067, height, radius);
                    RedRailBlock.slant(boxes, 6.6909, 8.9909, 7.8409, height + .3827, radius, 22.5, 1);
                    RedRailBlock.slant(boxes, 7.1163, 17.4985, 12.3824, height + 4.383, radius, 45, slopeSegments / 2);
                }
                case TOP -> {
                    RedRailBlock.slant(boxes, -1.4985, 8.8837, 3.6176, height - 4.3824, radius, 45, slopeSegments / 2);
                    RedRailBlock.slant(boxes, 7.0091, 9.3091, 8.1591, height - .3821, radius, 22.5, 1);
                    RedRailBlock.pipe(boxes, 8.933, 16, height + .0006, radius);
                }
            }
        }
        return boxes.toArray(double[][]::new);
    }
}
