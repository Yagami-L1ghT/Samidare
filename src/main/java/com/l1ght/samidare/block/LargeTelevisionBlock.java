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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

public final class LargeTelevisionBlock extends ExportedMultiBlock {
    private final boolean wallMounted;

    public LargeTelevisionBlock(Properties properties, boolean wallMounted) {
        super(properties, 3, 2,index -> outlines(index, wallMounted));
        this.wallMounted = wallMounted;
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, false));
    }

    @Override
    protected boolean needsSupport(int col) {
        return !wallMounted;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockStateProperties.LIT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            boolean lit = !state.getValue(BlockStateProperties.LIT);
            setAll(level, state, pos, part -> part.setValue(BlockStateProperties.LIT, lit));
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, .35f, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static double[][] outlines(int index, boolean wallMounted) {
        int col = index % 3, row = index / 3;
        double left = col == 0 ? 1.8 : 0, right = col == 2 ? 14.2 : 16;
        double top = row == 1 ? (wallMounted ? 9 : 8.4) : 16;
        var panel = Shape.b(left, !wallMounted && row == 0 ? 2 : 0, wallMounted ? 12.8 : 6.4,
                right, top, wallMounted ? 16 : 8.7);
        if (wallMounted || row != 0) return new double[][]{panel};
        var stand = Shape.b(col == 0 ? 9 : 0, 0, 6.4, col == 2 ? 7 : 16, 2, 10.6);
        return new double[][]{panel, stand};
    }
}
