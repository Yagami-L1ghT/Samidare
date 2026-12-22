package com.l1ght.samidare.board;

import com.l1ght.samidare.block.ExportedMultiBlock;
import com.l1ght.samidare.block.Shape;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class ClassroomBoardBlock extends ExportedMultiBlock implements EntityBlock {
    public static final BooleanProperty EDITED = BooleanProperty.create("edited");
    private static final double[][] LOWER = {Shape.b(0, 3.4, 11.9, 16, 4.7, 16), Shape.b(0, 4.6, 14.3, 16, 16, 16)};
    private static final double[][] UPPER = {Shape.b(0, 0, 14.2, 16, 15.4, 16)};

    public ClassroomBoardBlock(Properties properties, boolean blank) {
        super(properties, 3, 2, index -> index < 3 ? LOWER : UPPER);
        registerDefaultState(defaultBlockState().setValue(EDITED, blank));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(EDITED);
    }

    @Override
    protected boolean needsSupport(int col) {
        return false;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (!anchor(state)) return null;
        var board = new BoardBlockEntity(pos, state);
        board.w = 3;
        board.h = 2;
        return board;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) BoardPackets.open(serverPlayer, pos);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
