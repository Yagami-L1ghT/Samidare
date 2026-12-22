package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

public class ColorMultiBlock extends MultiBlock {
    public ColorMultiBlock(Properties p, int w, int h, double[]... boxes) {
        super(p, w, h, boxes);
        registerDefaultState(defaultBlockState().setValue(Props.COLOR, Props.Paint.RED));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(Props.COLOR);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult hit) {
        if (!pl.isShiftKeyDown()) return InteractionResult.PASS;
        if (!l.isClientSide()) {
            Props.Paint next = s.cycle(Props.COLOR).getValue(Props.COLOR);
            setAll(l, s, p, o -> o.setValue(Props.COLOR, next));
        }
        return (l.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
