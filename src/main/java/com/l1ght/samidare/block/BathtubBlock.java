package com.l1ght.samidare.block;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BathtubBlock extends PlanarMultiBlock implements BasinWater.Fixture {
    public static final BooleanProperty FILLED = BooleanProperty.create("filled");
    private static final double[][] LEFT = {
            Shape.b(0, 0, .6, 16, 3.2, 16), Shape.b(0, 3.2, .6, 16, 14.4, 3.2),
            Shape.b(0, 3.2, 13.6, 16, 14.4, 16), Shape.b(0, 3.2, 3.2, 2.4, 14.4, 13.6)
    };
    private static final double[][] RIGHT = {
            Shape.b(0, 0, .6, 16, 3.2, 16), Shape.b(0, 3.2, .6, 16, 14.4, 3.2),
            Shape.b(0, 3.2, 13.6, 16, 14.4, 16), Shape.b(9.6, 3.2, 3.2, 16, 14.6, 13.6)
    };

    public BathtubBlock(Properties properties, List<Cell> parts, double[] box) {
        super(properties, parts, true, box);
        registerDefaultState(defaultBlockState().setValue(FILLED, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FILLED);
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        return Shape.of(state.getValue(X) == 0 ? LEFT : RIGHT, state.getValue(FACING), 0, 0);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        int x = state.getValue(X);
        if (!state.getValue(FILLED) || state.getValue(Z) != 0 || x > 1) return super.getFluidState(state);
        return BasinWater.state(x == 0 ? BasinWater.Basin.TUB_LEFT : BasinWater.Basin.TUB_RIGHT, state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos anchor = anchorPos(state, pos);
        if (!isComplete(level, state, anchor)) return InteractionResult.FAIL;
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                boolean fill = !level.getBlockState(anchor).getValue(FILLED);
                setAll(level, state, pos, part -> part.setValue(FILLED, fill));
                level.playSound(null, pos, fill ? SoundEvents.BUCKET_EMPTY : SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, .5f, 1);
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
        return FurnitureSeat.sit(level, anchor, player, state.getValue(FACING).getClockWise(), .21, .5);
    }
}
