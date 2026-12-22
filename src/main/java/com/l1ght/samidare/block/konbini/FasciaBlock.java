package com.l1ght.samidare.block.konbini;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.block.WallFixtureBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public final class FasciaBlock extends FacingBlock {
    public FasciaBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(Props.UP, false).setValue(Props.DOWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Props.UP, Props.DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        BlockPos pos = context.getClickedPos();
        var level = context.getLevel();
        Direction face = context.getClickedFace();
        BlockState clicked = level.getBlockState(pos.relative(face.getOpposite()));
        Direction adjoining = adjoiningFacing(clicked, face);
        if (adjoining != null) {
            state = state.setValue(FACING, adjoining);
        } else if (face.getAxis().isHorizontal()) {
            state = state.setValue(FACING, face);
        }
        return connect(state, level, pos);
    }

    public static Direction adjoiningFacing(BlockState state, Direction exit) {
        if (state.getBlock() instanceof FasciaBlock && exit.getAxis() != state.getValue(FACING).getAxis()) {
            return state.getValue(FACING);
        }
        return state.getBlock() instanceof WallFixtureBlock fixture && exit.getAxis().isHorizontal()
                ? fixture.adjoiningFacing(state, exit) : null;
    }

    public BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        return link(link(state, Direction.UP, level.getBlockState(pos.above())), Direction.DOWN, level.getBlockState(pos.below()));
    }

    private static BlockState link(BlockState state, Direction direction, BlockState neighbor) {
        boolean same = neighbor.getBlock() instanceof FasciaBlock && state.getValue(FACING) == neighbor.getValue(FACING);
        return state.setValue(direction == Direction.UP ? Props.UP : Props.DOWN, same);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction direction,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return direction.getAxis().isVertical() ? link(state, direction, neighbor) : state;
    }

    @Override
    protected double[][] boxes(BlockState state) {
        return new double[][]{Shape.b(0, state.getValue(Props.DOWN) ? 0 : .75, 3.5,
                16, state.getValue(Props.UP) ? 16 : 15.25, 16)};
    }

    public static String modelSuffix(boolean up, boolean down) {
        return "_flush" + (up ? "_up" : "") + (down ? "_down" : "");
    }
}
