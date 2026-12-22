package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** A bin with fixed openings and an optional display of its contents. */
public class OpenBinBlock extends MultiBlock {
    public static final BooleanProperty FILLED = BooleanProperty.create("filled");

    public OpenBinBlock(Properties properties, double[]... boxes) {
        this(properties, 1, boxes);
    }

    private OpenBinBlock(Properties properties, int width, double[]... boxes) {
        super(properties, width, 1, boxes);
        registerDefaultState(defaultBlockState().setValue(FILLED, false));
    }

    public static OpenBinBlock station(Properties properties) {
        return new StationCabinet(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FILLED);
    }

    @Override
    protected boolean hasCol() {
        return false;
    }

    @Override
    protected boolean needsSupport(int col) {
        return false;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            boolean filled = !state.getValue(FILLED);
            setAll(level, state, pos, member -> member.setValue(FILLED, filled));
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    private static final class StationCabinet extends OpenBinBlock {
        private StationCabinet(Properties properties) {
            super(properties, 3, Shape.b(-32, 0, 0, 16, 16, 14.62));
        }

        @Override
        protected boolean hasCol() {
            return true;
        }
    }
}
