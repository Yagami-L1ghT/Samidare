package com.l1ght.samidare.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ParkShrubPlanterBlock extends Block {
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final VoxelShape BED = Block.box(0, 0, 0, 16, 10, 16);

    public ParkShrubPlanterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(ParkShrubPlanterBlock::new);
    }

    /** Bits 0–3 join edges. Bits 4–7 denote a missing diagonal between two joined edges. */
    public int connections(BlockGetter level, BlockPos pos) {
        int mask = 0;
        for (int i = 0; i < SIDES.length; i++) {
            if (isPlanter(level, pos.relative(SIDES[i]))) mask |= 1 << i;
        }
        for (int i = 0; i < SIDES.length; i++) {
            int next = (i + 1) % SIDES.length;
            int edges = 1 << i | 1 << next;
            if ((mask & edges) == edges && !isPlanter(level, pos.relative(SIDES[i]).relative(SIDES[next]))) {
                mask |= 1 << (4 + i);
            }
        }
        return mask;
    }

    private boolean isPlanter(BlockGetter level, BlockPos pos) {
        return (!(level instanceof LevelReader reader) || reader.hasChunkAt(pos)) && level.getBlockState(pos).is(this);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BED;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(this)) refresh(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        super.onRemove(state, level, pos, replacement, moving);
        if (!replacement.is(this)) refresh(level, pos);
    }

    private void refresh(Level level, BlockPos pos) {
        if (level.isClientSide) return;
        for (BlockPos point : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            if (point.equals(pos) || !isPlanter(level, point)) continue;
            BlockState other = level.getBlockState(point);
            level.sendBlockUpdated(point.immutable(), other, other, UPDATE_CLIENTS);
        }
    }
}
