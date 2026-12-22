package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;

public final class TicketGateBlock extends FacingBlock {
    private static final double[] WING = Shape.b(5.875, 5.75, 7.75, 15.375, 10, 8.25);
    private final double[][] closed;

    public TicketGateBlock(Properties properties, double[]... boxes) {
        super(properties, boxes);
        closed = java.util.Arrays.copyOf(boxes, boxes.length + 1);
        closed[boxes.length] = WING;
        registerDefaultState(defaultBlockState().setValue(OPEN, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OPEN);
    }

    @Override
    protected double[][] boxes(BlockState state) {
        return state.getValue(OPEN) ? super.boxes(state) : closed;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, state.cycle(OPEN));
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, .35f, 1.25f);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
