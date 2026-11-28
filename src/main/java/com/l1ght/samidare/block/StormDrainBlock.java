package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

public class StormDrainBlock extends DrainBlock {
    public StormDrainBlock(Properties p) {
        super(p);
    }

    @Override
    protected BlockState connect(BlockState s, BlockGetter l, BlockPos p) {
        for (var e : SIDES.entrySet()) {
            BlockState n = l.getBlockState(p.relative(e.getKey()));
            s = s.setValue(e.getValue(), n.getBlock() instanceof StormDrainBlock || n.getBlock() instanceof ManholeBlock);
        }
        return s;
    }
}
