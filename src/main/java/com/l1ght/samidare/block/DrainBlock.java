package com.l1ght.samidare.block;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

public abstract class DrainBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    public static final Map<Direction, BooleanProperty> SIDES = Map.of(Direction.NORTH, BlockStateProperties.NORTH,
            Direction.EAST, BlockStateProperties.EAST, Direction.SOUTH, BlockStateProperties.SOUTH,
            Direction.WEST, BlockStateProperties.WEST);

    protected DrainBlock(Properties p) {
        super(p);
        BlockState s = stateDefinition.any().setValue(WATERLOGGED, false);
        for (BooleanProperty side : SIDES.values()) s = s.setValue(side, false);
        registerDefaultState(s);
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return GuardrailBlock.rotateArms(state, SIDES, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return GuardrailBlock.mirrorArms(state, SIDES, mirror);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(WATERLOGGED, BlockStateProperties.NORTH, BlockStateProperties.EAST, BlockStateProperties.SOUTH, BlockStateProperties.WEST);
    }

    protected abstract BlockState connect(BlockState s, BlockGetter l, BlockPos p);

    protected boolean acceptsRain(BlockState s) {
        return true;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return connect(defaultBlockState().setValue(WATERLOGGED, c.getLevel().getFluidState(c.getClickedPos()).getType() == Fluids.WATER),
                c.getLevel(), c.getClickedPos());
    }

    @Override
    protected FluidState getFluidState(BlockState s) {
        return s.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(s);
    }

    @Override
    protected BlockState updateShape(BlockState s, net.minecraft.world.level.LevelReader l,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos p, net.minecraft.core.Direction d,
            BlockPos np, BlockState n, net.minecraft.util.RandomSource random) {
        if (s.getValue(WATERLOGGED)) ticks.scheduleTick(p, Fluids.WATER, Fluids.WATER.getTickDelay(l));
        return connect(s, l, p);
    }

    @Override
    public void handlePrecipitation(BlockState s, Level l, BlockPos p, Biome.Precipitation precipitation) {
        if (precipitation == Biome.Precipitation.RAIN && !s.getValue(WATERLOGGED) && acceptsRain(s) && l.getRandom().nextInt(4) == 0)
            l.setBlockAndUpdate(p, s.setValue(WATERLOGGED, true));
    }

    @Override
    protected float getShadeBrightness(BlockState s, BlockGetter l, BlockPos p) {
        return 1;
    }
}
