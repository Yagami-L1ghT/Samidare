package com.l1ght.samidare.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

public abstract class AeroBarBlock extends FacingBlock {
    private static final EnumProperty<Props.AeroColor> COLOR = EnumProperty.create("color", Props.AeroColor.class,
            Props.AeroColor.BLUE, Props.AeroColor.LIME);

    protected AeroBarBlock(Properties properties, double[]... boxes) {
        super(properties, boxes);
        registerDefaultState(defaultBlockState().setValue(COLOR, Props.AeroColor.BLUE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(COLOR);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        Direction side = context.getClickedFace();
        if (!side.getAxis().isHorizontal()) return state;
        Direction port = side.getOpposite();
        BlockState neighbor = context.getLevel().getBlockState(context.getClickedPos().relative(port));
        if (neighbor.getBlock() instanceof AeroBarBlock bar) {
            Direction front = bar.frontAtPort(neighbor.getValue(FACING), side);
            if (front != null) return state.setValue(FACING, placementFacing(front, port));
        }
        return state;
    }

    protected Direction placementFacing(Direction portFront, Direction port) {
        return portFront;
    }

    protected abstract Direction frontAtPort(Direction facing, Direction side);

    protected final boolean connects(BlockState state, BlockState neighbor, Direction side) {
        if (!(neighbor.getBlock() instanceof AeroBarBlock bar)) return false;
        Direction front = frontAtPort(state.getValue(FACING), side);
        return front != null && front == bar.frontAtPort(neighbor.getValue(FACING), side.getOpposite());
    }

    public final String model(BlockState state) {
        return "aero_bar_" + form(state) + state.getValue(COLOR).suffix(Props.AeroColor.BLUE);
    }

    protected abstract String form(BlockState state);

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (!level.isClientSide()) level.setBlock(pos, state.cycle(COLOR), UPDATE_CLIENTS);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    public static final class Straight extends AeroBarBlock {
        private static final double[] LEFT_END = Shape.b(0, 0, 4, 3, 16, 10);
        private static final double[] RIGHT_END = Shape.b(13, 0, 4, 16, 16, 10);
        private static final double[][] SINGLE = {LEFT_END, Shape.b(3, 0, 1, 13, 16, 13), RIGHT_END};
        private static final double[][] CLOSED_LEFT = {LEFT_END, Shape.b(3, 0, 1, 16, 16, 13)};
        private static final double[][] CLOSED_RIGHT = {Shape.b(0, 0, 1, 13, 16, 13), RIGHT_END};
        private static final double[][] THROUGH = {Shape.b(0, 0, 1, 16, 16, 13)};

        public Straight(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(Props.CONN4, Props.Conn.SINGLE));
        }

        @Override
        protected MapCodec<Straight> codec() {
            return simpleCodec(Straight::new);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(Props.CONN4);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return connect(super.getStateForPlacement(context), context.getLevel(), context.getClickedPos());
        }

        @Override
        protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
            return side.getAxis().isHorizontal() ? connect(state, level, pos) : state;
        }

        public BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
            Direction facing = state.getValue(FACING);
            Direction east = facing.getClockWise();
            Direction west = facing.getCounterClockWise();
            return state.setValue(Props.CONN4, Props.Conn.of(
                    connects(state, level.getBlockState(pos.relative(east)), east),
                    connects(state, level.getBlockState(pos.relative(west)), west)));
        }

        @Override
        protected Direction frontAtPort(Direction facing, Direction side) {
            return side.getAxis().isHorizontal() && side.getAxis() != facing.getAxis() ? facing : null;
        }

        @Override
        protected String form(BlockState state) {
            return switch (state.getValue(Props.CONN4)) {
                case LEFT -> "end_right";
                case RIGHT -> "end_left";
                case MIDDLE -> "straight";
                default -> "single";
            };
        }

        @Override
        protected double[][] boxes(BlockState state) {
            return switch (state.getValue(Props.CONN4)) {
                case LEFT -> CLOSED_RIGHT;
                case RIGHT -> CLOSED_LEFT;
                case MIDDLE -> THROUGH;
                default -> SINGLE;
            };
        }
    }

    public static final class Corner extends AeroBarBlock {
        public Corner(Properties properties) {
            super(properties, Shape.b(0, 0, 1, 11, 16, 13), Shape.b(11, 0, 3, 15, 16, 13),
                    Shape.b(3, 0, 13, 15, 16, 16));
        }

        @Override
        protected MapCodec<Corner> codec() {
            return simpleCodec(Corner::new);
        }

        @Override
        protected Direction placementFacing(Direction portFront, Direction port) {
            return port == portFront.getClockWise() ? portFront.getCounterClockWise() : portFront;
        }

        @Override
        protected Direction frontAtPort(Direction facing, Direction side) {
            if (side == facing.getCounterClockWise()) return facing;
            return side == facing.getOpposite() ? facing.getClockWise() : null;
        }

        @Override
        protected boolean skipRendering(BlockState state, BlockState neighbor, Direction side) {
            return connects(state, neighbor, side) || super.skipRendering(state, neighbor, side);
        }

        @Override
        protected String form(BlockState state) {
            return "corner";
        }
    }
}
