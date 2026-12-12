package com.l1ght.samidare.urban;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

final class UtilityStay {
    private static final String CABLE = "utility_pole_stay";
    private static final String ANCHOR = "utility_pole_stay_guard";

    static boolean handles(String id) {
        return id.equals(CABLE) || id.equals(ANCHOR);
    }

    static StreetPlacement snap(StreetBlock block, BlockPlaceContext context) {
        var face = context.getClickedFace();
        var level = context.getLevel();
        var target = context.getClickedPos();
        var clicked = context.replacingClickedOnBlock() ? target : target.relative(face.getOpposite());
        var support = level.getBlockState(clicked);
        if (face.getAxis().isHorizontal() && StreetBlock.isUtilityPoleSection(support)) {
            if (!block.id().equals(CABLE)) return null;
            if (level.getBlockState(target.below()).canBeReplaced(context)) {
                return new StreetPlacement(target.below(), block.state("pole_taut", face.getOpposite()));
            }
            return new StreetPlacement(target, block.state("pole", face.getOpposite()));
        }
        if (!isCable(support)) return null;
        var facing = support.getValue(FACING);
        // The highlighted cable belongs to the upper cell. Its next lower
        // endpoint lies one block down and one block away from the pole.
        return new StreetPlacement(clicked.below().relative(facing.getOpposite()), block.state("base", facing));
    }

    static BlockState place(StreetBlock block, BlockState state, BlockPlaceContext context) {
        var pos = context.getClickedPos();
        var level = context.getLevel();
        for (var direction : Direction.Plane.HORIZONTAL) {
            if (upperCable(level, pos, direction)) return block.state("base", direction);
        }
        return block.id().equals(ANCHOR) ? state : null;
    }

    static boolean cableSupported(BlockGetter level, BlockPos pos, Direction facing, String form) {
        var mount = pos.relative(facing).above(form.equals("pole_taut") ? 1 : 0);
        return StreetBlock.isUtilityPoleSection(level.getBlockState(mount))
                || upperCable(level, pos, facing);
    }

    static BlockState connect(StreetBlock block, BlockState state, BlockGetter level, BlockPos pos) {
        var front = state.getValue(FACING);
        if (block.id().equals(ANCHOR)) {
            return block.state(upperCable(level, pos, front) ? "base" : "anchor", front);
        }
        if (block.form(state).equals("pole_taut") && StreetBlock.isUtilityPoleSection(level.getBlockState(pos.above().relative(front)))) {
            return state;
        }
        return block.state(StreetBlock.isUtilityPoleSection(level.getBlockState(pos.relative(front))) ? "pole" : "base", front);
    }

    private static boolean isCable(BlockState state) {
        return state.getBlock() instanceof StreetBlock block && block.id().equals(CABLE);
    }

    private static boolean upperCable(BlockGetter level, BlockPos pos, Direction facing) {
        var upper = level.getBlockState(pos.above().relative(facing));
        return isCable(upper) && upper.getValue(FACING) == facing;
    }

    static void scheduleLower(Level level, BlockPos pos, BlockState state) {
        if (!isCable(state)) return;
        var lower = pos.below().relative(state.getValue(FACING).getOpposite());
        if (level.hasChunkAt(lower) && level.getBlockState(lower).getBlock() instanceof StreetBlock block && handles(block.id())) {
            level.scheduleTick(lower, block, 1);
        }
    }

    static void scheduleAttachments(Level level, BlockPos pos) {
        for (var side : Direction.Plane.HORIZONTAL) {
            var below = pos.below().relative(side);
            if (!level.hasChunkAt(below)) continue;
            var cable = level.getBlockState(below);
            if (isCable(cable) && cable.getValue(FACING) == side.getOpposite()) {
                level.scheduleTick(below, cable.getBlock(), 1);
            }
        }
    }

    private UtilityStay() {}
}
