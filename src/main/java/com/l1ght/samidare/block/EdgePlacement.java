package com.l1ght.samidare.block;

import java.util.function.BiPredicate;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Placement rules only: existing facings and model rotations are never migrated. */
public final class EdgePlacement {
    private EdgePlacement() {}

    public static Direction front(BlockPlaceContext context) {
        return context.getHorizontalDirection().getOpposite();
    }

    public static Direction mountedFront(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return face.getAxis().isHorizontal() ? face : front(context);
    }

    /**
     * The long edge runs across the player's view. Clicking a fitting's end, or
     * filling beside an unambiguous length of the same run, keeps its mounting
     * plane instead of turning the new piece with the player's yaw.
     */
    public static BlockState extend(BlockPlaceContext context, BlockState fallback,
            BiPredicate<BlockState, Direction> end, java.util.function.UnaryOperator<BlockState> align) {
        Direction clickedFrom = context.getClickedFace().getOpposite();
        BlockState candidate = null;
        boolean ambiguous = false;
        Direction original = fallback.getValue(HorizontalDirectionalBlock.FACING);
        BlockState matchingFront = null;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var level = context.getLevel();
            var pos = context.getClickedPos().relative(side);
            if (!level.hasChunkAt(pos)) continue;
            BlockState neighbor = level.getBlockState(pos);
            if (!neighbor.hasProperty(HorizontalDirectionalBlock.FACING)) continue;
            Direction facing = neighbor.getValue(HorizontalDirectionalBlock.FACING);
            if (facing.getAxis() == side.getAxis() || !end.test(neighbor, side.getOpposite())) continue;
            BlockState aligned = align.apply(neighbor);
            if (side == clickedFrom) return aligned;
            if (facing == original) matchingFront = aligned;
            if (candidate != null && candidate != aligned) ambiguous = true;
            candidate = aligned;
        }
        return matchingFront != null ? matchingFront : candidate == null || ambiguous ? fallback : candidate;
    }
}
