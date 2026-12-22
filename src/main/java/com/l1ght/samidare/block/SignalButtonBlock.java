package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED;
import net.minecraft.world.phys.BlockHitResult;

public class SignalButtonBlock extends SignalMountBlock {
    private final boolean latched;

    public SignalButtonBlock(Properties properties, double[]... boxes) {
        this(properties, false, boxes);
    }

    public SignalButtonBlock(Properties properties, boolean latched, double[]... boxes) {
        super(properties, boxes);
        this.latched = latched;
        registerDefaultState(defaultBlockState().setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWERED);
    }

    @Override
    protected boolean isSignalSource(BlockState state) { return true; }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return state.getValue(POWERED) ? 15 : 0;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) return super.useWithoutItem(state, level, pos, player, hit);
        if (level instanceof ServerLevel world && player.mayBuild() && level.mayInteract(player, pos)) {
            boolean next = !latched || !state.getValue(POWERED);
            level.setBlock(pos, state.setValue(POWERED, next), UPDATE_ALL);
            level.updateNeighborsAt(pos, this);
            if (!latched) level.scheduleTick(pos, this, 20);
            level.playSound(null, pos, next ? SoundEvents.STONE_BUTTON_CLICK_ON : SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS);
            player.sendOverlayMessage(Component.translatable(latched ? next ? "message.samidare.signal_control.on"
                    : "message.samidare.signal_control.off" : "message.samidare.signal_control.pulse"));
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!latched && state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, false), UPDATE_ALL);
            level.updateNeighborsAt(pos, this);
        }
    }
}
