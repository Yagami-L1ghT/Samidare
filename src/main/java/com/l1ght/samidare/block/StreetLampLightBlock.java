package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class StreetLampLightBlock extends FacingBlock {
    public StreetLampLightBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        return Shapes.empty();
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
            net.minecraft.util.RandomSource random) {
        var facing = state.getValue(FACING);
        BlockState lamp = level.getBlockState(pos.relative(facing.getOpposite()));
        if (!(lamp.getBlock() instanceof StreetLampBlock) || lamp.getValue(FACING) != facing) level.removeBlock(pos, false);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction direction,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        var facing = state.getValue(FACING);
        if (direction == facing.getOpposite()
                && (!(neighbor.getBlock() instanceof StreetLampBlock) || neighbor.getValue(FACING) != facing)) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }
}
