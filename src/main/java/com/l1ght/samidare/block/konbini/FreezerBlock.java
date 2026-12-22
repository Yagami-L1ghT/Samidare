package com.l1ght.samidare.block.konbini;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Shape;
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

public final class FreezerBlock extends FacingBlock {
    private static final double[] CABINET = Shape.b(.35, 0, .95, 15.65, 11.4, 15.19);

    public FreezerBlock(Properties properties) {
        super(properties, CABINET);
        registerDefaultState(defaultBlockState().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OPEN);
    }

    @Override
    protected double[][] boxes(BlockState state) {
        return new double[][]{CABINET, state.getValue(OPEN)
                ? Shape.b(.8, 11.4, 1.2, 7.92, 12.85, 14.8)
                : Shape.b(.8, 11.4, 1.2, 15.2, 12.21, 14.8)};
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            level.setBlock(pos, state.cycle(OPEN), UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, .33f, 1.36f);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
