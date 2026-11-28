package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class StreetLampBlock extends FacingBlock {
    public StreetLampBlock(Properties properties) {
        super(properties, Shape.b(6.5, 0, 6.5, 9.5, 14.2, 9.5), Shape.b(7.5, 12.6, 0, 8.5, 16, 8));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moved) {
        super.onPlace(state, level, pos, previous, moved);
        if (level.isClientSide || previous == state) return;
        if (previous.is(this)) clearLight(level, pos, previous.getValue(FACING));
        level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moved) {
        if (!level.isClientSide && from.equals(pos.relative(state.getValue(FACING)))) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Direction facing = state.getValue(FACING);
        BlockPos light = pos.relative(facing);
        if (level.hasChunkAt(light) && level.getBlockState(light).isAir()) {
            level.setBlock(light, SamidareContent.STREET_LAMP_LIGHT.get().defaultBlockState().setValue(FACING, facing), UPDATE_ALL);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        super.onRemove(state, level, pos, replacement, moved);
        if (!level.isClientSide && !replacement.is(this)) clearLight(level, pos, state.getValue(FACING));
    }

    private static void clearLight(Level level, BlockPos pos, Direction facing) {
        BlockPos light = pos.relative(facing);
        if (!level.hasChunkAt(light)) return;
        BlockState state = level.getBlockState(light);
        if (state.is(SamidareContent.STREET_LAMP_LIGHT.get()) && state.getValue(FACING) == facing) {
            level.setBlock(light, Blocks.AIR.defaultBlockState(), UPDATE_ALL);
        }
    }
}
