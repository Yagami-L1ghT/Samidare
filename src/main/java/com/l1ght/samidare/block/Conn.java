package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class Conn {
    public static boolean linked(BlockGetter l, BlockPos p, Block self, Direction f, Direction side) {
        BlockState n = l.getBlockState(p.relative(side));
        return n.is(self) && n.getValue(HorizontalDirectionalBlock.FACING) == f;
    }

    public static Props.Conn line(BlockGetter l, BlockPos p, Block self, Direction f) {
        return Props.Conn.of(linked(l, p, self, f, f.getClockWise()), linked(l, p, self, f, f.getCounterClockWise()));
    }

    public static Props.Conn corner(BlockGetter l, BlockPos p, Block self, Direction f,
            Direction outerBase, Direction innerBase) {
        BlockState back = l.getBlockState(p.relative(f.getOpposite()));
        if (back.is(self) && back.getValue(HorizontalDirectionalBlock.FACING).getAxis() != f.getAxis()) {
            return back.getValue(HorizontalDirectionalBlock.FACING) == outerBase
                    ? Props.Conn.OUTER : Props.Conn.OUTER_FLIP;
        }
        BlockState front = l.getBlockState(p.relative(f));
        if (front.is(self) && front.getValue(HorizontalDirectionalBlock.FACING).getAxis() != f.getAxis()) {
            return front.getValue(HorizontalDirectionalBlock.FACING) == innerBase
                    ? Props.Conn.INNER : Props.Conn.INNER_FLIP;
        }
        return Props.Conn.SINGLE;
    }

    private Conn() {
    }
}
