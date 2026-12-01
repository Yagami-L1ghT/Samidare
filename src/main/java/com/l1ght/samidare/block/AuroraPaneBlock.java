package com.l1ght.samidare.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class AuroraPaneBlock extends IronBarsBlock {
    public static final MapCodec<AuroraPaneBlock> CODEC = simpleCodec(AuroraPaneBlock::new);

    public AuroraPaneBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<AuroraPaneBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbor, Direction side) {
        // The baked model hides only the parts of a stacked pane that actually touch.
        if (side.getAxis().isVertical()) return false;
        if (neighbor.getBlock() instanceof AuroraPaneBlock) {
            return state.getValue(PROPERTY_BY_DIRECTION.get(side))
                    && neighbor.getValue(PROPERTY_BY_DIRECTION.get(side.getOpposite()));
        }
        return super.skipRendering(state, neighbor, side);
    }

    BlockState refreshConnections(BlockState state, LevelReader level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos adjacent = pos.relative(side);
            if (!level.hasChunkAt(adjacent)) continue;
            BlockState neighbor = level.getBlockState(adjacent);
            state = state.setValue(PROPERTY_BY_DIRECTION.get(side),
                    attachsTo(neighbor, neighbor.isFaceSturdy(level, adjacent, side.getOpposite())));
        }
        return state;
    }
}
