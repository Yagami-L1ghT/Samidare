package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

public class KerbGutterBlock extends ConnBlock implements SimpleWaterloggedBlock {
    public KerbGutterBlock(Properties p) {
        super(p, Shape.b(0, 0, 0, 16, 16, 16));
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(BlockStateProperties.WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return super.getStateForPlacement(c).setValue(BlockStateProperties.WATERLOGGED,
                c.getLevel().getFluidState(c.getClickedPos()).getType() == Fluids.WATER);
    }

    @Override
    protected FluidState getFluidState(BlockState s) {
        return s.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(s);
    }

    @Override
    protected BlockState updateShape(BlockState s, net.minecraft.world.level.LevelReader l,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos p, net.minecraft.core.Direction d,
            BlockPos np, BlockState n, net.minecraft.util.RandomSource random) {
        if (s.getValue(BlockStateProperties.WATERLOGGED)) ticks.scheduleTick(p, Fluids.WATER, Fluids.WATER.getTickDelay(l));
        return super.updateShape(s, l, ticks, p, d, np, n, random);
    }

    @Override
    public void handlePrecipitation(BlockState s, Level l, BlockPos p, Biome.Precipitation precipitation) {
        if (precipitation == Biome.Precipitation.RAIN && !s.getValue(BlockStateProperties.WATERLOGGED) && l.getRandom().nextInt(4) == 0)
            l.setBlockAndUpdate(p, s.setValue(BlockStateProperties.WATERLOGGED, true));
    }
}
