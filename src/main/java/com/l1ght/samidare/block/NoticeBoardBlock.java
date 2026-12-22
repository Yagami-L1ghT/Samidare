package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class NoticeBoardBlock extends FacingBlock {
    public enum Content implements Props.Named { WANTED, MISSING, TRAFFIC, LOST }
    public static final EnumProperty<Content> CONTENT = EnumProperty.create("content", Content.class);

    public NoticeBoardBlock(Properties properties, double[][] boxes) {
        super(properties, boxes);
        registerDefaultState(defaultBlockState().setValue(CONTENT, Content.WANTED));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CONTENT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.mayBuild()) return InteractionResult.PASS;
        if (!level.isClientSide()) level.setBlock(pos, state.cycle(CONTENT), UPDATE_CLIENTS);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
