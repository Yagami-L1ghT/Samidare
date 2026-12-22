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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class AeroJellyGlassBlock extends FacingBlock {
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    private static final double[][] LOWER_JOINT = {Shape.b(0, 0, 6, 16, 1, 10)};
    private static final double[][] UPPER_JOINT = {Shape.b(0, 15, 6, 16, 16, 10)};

    public AeroJellyGlassBlock(Properties properties) {
        super(properties, Shape.b(0, 0, 7, 16, 16, 9),
                Shape.b(0, 1, 6, 16, 15, 7), Shape.b(0, 1, 9, 16, 15, 10));
        registerDefaultState(defaultBlockState().setValue(Props.AERO_COLOR, Props.AeroColor.BLUE)
                .setValue(UP, false).setValue(DOWN, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(AeroJellyGlassBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Props.AERO_COLOR, UP, DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction facing = state.getValue(FACING);
        for (Direction side : new Direction[]{context.getClickedFace().getOpposite(), Direction.DOWN, Direction.UP,
                facing.getClockWise(), facing.getCounterClockWise(), facing, facing.getOpposite()}) {
            BlockState neighbor = level.getBlockState(pos.relative(side));
            if (!neighbor.is(this)) continue;
            Direction neighborFacing = neighbor.getValue(FACING);
            if (side.getAxis() != neighborFacing.getAxis()) {
                return refreshStack(level, pos, state.setValue(FACING, neighborFacing));
            }
        }
        return refreshStack(level, pos, state);
    }

    BlockState refreshStack(BlockGetter level, BlockPos pos, BlockState state) {
        return state.setValue(UP, samePlane(state, level.getBlockState(pos.above())))
                .setValue(DOWN, samePlane(state, level.getBlockState(pos.below())));
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return switch (side) {
            case UP -> state.setValue(UP, samePlane(state, neighbor));
            case DOWN -> state.setValue(DOWN, samePlane(state, neighbor));
            default -> state;
        };
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbor, Direction side) {
        return (side.getAxis().isHorizontal() && side.getAxis() != state.getValue(FACING).getAxis()
                && samePlane(state, neighbor)) || super.skipRendering(state, neighbor, side);
    }

    private boolean samePlane(BlockState state, BlockState neighbor) {
        return neighbor.is(this) && neighbor.getValue(FACING).getAxis() == state.getValue(FACING).getAxis();
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        VoxelShape shape = super.computeShape(state);
        Direction facing = state.getValue(FACING);
        if (state.getValue(DOWN)) {
            shape = Shapes.or(shape, Shape.unclipped(LOWER_JOINT, facing));
        }
        if (state.getValue(UP)) {
            shape = Shapes.or(shape, Shape.unclipped(UPPER_JOINT, facing));
        }
        return shape;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide()) level.setBlock(pos, state.cycle(Props.AERO_COLOR), UPDATE_CLIENTS);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
