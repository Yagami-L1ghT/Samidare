package com.l1ght.samidare.block.konbini;

import com.l1ght.samidare.block.ConnBlock;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.block.Shape;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

public class ShelfBlock extends ConnBlock {
    public ShelfBlock(Properties p) {
        super(p, Shape.b(0, 0, 1.5, 16, 16, 16));
        registerDefaultState(defaultBlockState().setValue(Props.GOODS, Props.Goods.DRINKS));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(Props.GOODS);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult hit) {
        if (!pl.isShiftKeyDown()) return InteractionResult.PASS;
        if (!l.isClientSide()) l.setBlock(p, s.cycle(Props.GOODS), 3);
        return (l.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
