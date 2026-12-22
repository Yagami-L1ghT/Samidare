package com.l1ght.samidare.block;

import com.l1ght.samidare.block.konbini.FasciaBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class WallFixtureBlock extends FacingBlock {
    private final boolean corner;

    public WallFixtureBlock(Properties properties, boolean corner, double[]... boxes) {
        super(properties, boxes);
        this.corner = corner;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        Direction face = context.getClickedFace();
        if (!face.getAxis().isHorizontal()) return state;
        BlockState support = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
        Direction adjoining = FasciaBlock.adjoiningFacing(support, face);
        if (adjoining == null) return state.setValue(FACING, EdgePlacement.mountedFront(context));
        return state.setValue(FACING, corner && face == adjoining.getClockWise() ? face : adjoining);
    }

    public Direction adjoiningFacing(BlockState state, Direction exit) {
        Direction facing = state.getValue(FACING);
        if (!corner) return exit.getAxis() != facing.getAxis() ? facing : null;
        if (exit == facing.getClockWise()) return facing;
        if (exit == facing.getOpposite()) return facing.getCounterClockWise();
        return null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!corner || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide()) level.setBlock(pos, state.setValue(FACING, state.getValue(FACING).getClockWise()), UPDATE_ALL);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
