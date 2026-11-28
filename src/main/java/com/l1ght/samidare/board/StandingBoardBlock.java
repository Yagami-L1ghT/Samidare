package com.l1ght.samidare.board;

import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.block.Shape;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.l1ght.samidare.block.Props;

public final class StandingBoardBlock extends MultiBlock implements EntityBlock {
    public final Board.Kind kind;

    public StandingBoardBlock(Properties properties, Board.Kind kind) {
        super(properties, 3, 3, Shape.b(12, 1, 7, 14, 16, 9), Shape.b(-30, 1, 7, -28, 16, 9),
                Shape.b(9, 0, 3, 16, 1, 13), Shape.b(-32, 0, 3, -25, 1, 13),
                Shape.b(-32, 16, 7.25, 16, 48, 8.75));
        this.kind = kind;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) BoardPackets.open(serverPlayer, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (!anchor(state)) return null;
        BoardBlockEntity board = new BoardBlockEntity(pos, state);
        board.w = 3;
        board.h = 2;
        return board;
    }

    @Override
    protected boolean needsSupport(int col) {
        return col != 1;
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        return com.l1ght.samidare.block.MultiBlock.rowOf(state) == 0 && state.getValue(Props.COL) == 1
                ? Shapes.empty() : super.computeShape(state);
    }
}
