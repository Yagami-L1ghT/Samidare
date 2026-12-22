package com.l1ght.samidare.block;

import com.l1ght.samidare.block.konbini.CounterBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BalconyDeckBlock extends CounterBlock {
    public static final BooleanProperty FLUSH = BooleanProperty.create("flush");
    private static final double[][] FLOOR_LOW = {Shape.b(0, 0, 0, 16, 6, 16)};
    private static final double[][] DRAIN_LOW = {Shape.b(0, 0, 0, 16, 4, 16)};

    public BalconyDeckBlock(Properties properties, double[]... boxes) {
        super(properties, boxes);
        registerDefaultState(defaultBlockState().setValue(FLUSH, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FLUSH);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return super.getStateForPlacement(context).setValue(FLUSH, true);
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        return Shape.unclipped(state.getValue(FLUSH) ? boxes : FLOOR_LOW, modelFacing(state));
    }

    private static InteractionResult adjust(BlockState state, Level level, BlockPos pos, Player player) {
        if (!player.isShiftKeyDown() || !player.mayBuild() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide()) level.setBlockAndUpdate(pos, state.cycle(FLUSH));
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return adjust(state, level, pos, player);
    }

    public static final class Drain extends FacingBlock {
        public Drain(Properties properties, double[]... boxes) {
            super(properties, boxes);
            registerDefaultState(defaultBlockState().setValue(FLUSH, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(FLUSH);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return super.getStateForPlacement(context).setValue(FLUSH, true);
        }

        @Override
        protected double[][] boxes(BlockState state) {
            return state.getValue(FLUSH) ? boxes : DRAIN_LOW;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            return adjust(state, level, pos, player);
        }
    }
}
