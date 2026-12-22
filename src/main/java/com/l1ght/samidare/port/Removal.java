package com.l1ght.samidare.port;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Callback for assemblies that need the old block entity as well as the new block state. */
public interface Removal {
    void samidare$removed(BlockState previous, Level level, BlockPos pos, BlockState next, boolean moving);
}
