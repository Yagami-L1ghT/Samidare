package com.l1ght.samidare.shrine;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Props;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public final class ShrineRopeBlock extends FacingBlock {
    public ShrineRopeBlock(Properties properties, double[][] boxes) {
        super(properties, boxes);
        registerDefaultState(defaultBlockState().setValue(Props.CONN4, Props.Conn.SINGLE));
    }

    @Override
    protected MapCodec<ShrineRopeBlock> codec() {
        return simpleCodec(properties -> new ShrineRopeBlock(properties, boxes));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Props.CONN4);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        Direction side = context.getClickedFace();
        var clicked = level.getBlockState(pos.relative(side.getOpposite()));
        Direction facing = context.getHorizontalDirection().getOpposite();
        if (side.getAxis().isHorizontal()) {
            if (clicked.is(this)) {
                Direction neighborFacing = clicked.getValue(FACING);
                if (neighborFacing.getAxis() != side.getAxis()) facing = neighborFacing;
            } else {
                facing = side;
            }
        }
        return connect(defaultBlockState().setValue(FACING, facing), level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        Direction.Axis axis = state.getValue(FACING).getAxis();
        return side.getAxis().isHorizontal() && side.getAxis() != axis ? connect(state, level, pos) : state;
    }

    public BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        var conn = state.getValue(Props.CONN4);
        boolean right = linked(level, pos.relative(facing.getClockWise()), facing, conn == Props.Conn.MIDDLE || conn == Props.Conn.RIGHT);
        boolean left = linked(level, pos.relative(facing.getCounterClockWise()), facing, conn == Props.Conn.MIDDLE || conn == Props.Conn.LEFT);
        return state.setValue(Props.CONN4, Props.Conn.of(right, left));
    }

    private boolean linked(BlockGetter level, BlockPos pos, Direction facing, boolean saved) {
        if (level instanceof net.minecraft.world.level.LevelReader reader && !reader.hasChunkAt(pos)) return saved;
        var other = level.getBlockState(pos);
        return other.is(this) && other.getValue(FACING).getAxis() == facing.getAxis();
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        var rotated = super.mirror(state, mirror);
        if (mirror == Mirror.NONE) return rotated;
        return rotated.setValue(Props.CONN4, switch (state.getValue(Props.CONN4)) {
            case LEFT -> Props.Conn.RIGHT;
            case RIGHT -> Props.Conn.LEFT;
            default -> state.getValue(Props.CONN4);
        });
    }
}
