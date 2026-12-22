package com.l1ght.samidare.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** One rollback entry for a partially placed multi-block. */
public record BlockSnapshot(Level level, BlockPos pos, BlockState state, CompoundTag data) {
    public static BlockSnapshot capture(Level level, BlockPos pos) {
        var entity = level.getBlockEntity(pos);
        return new BlockSnapshot(level, pos.immutable(), level.getBlockState(pos),
                entity == null ? null : entity.saveWithFullMetadata(level.registryAccess()));
    }

    public void restore() {
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var entity = level.getBlockEntity(pos);
        if (entity != null && data != null) {
            entity.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), data));
            entity.setChanged();
        }
    }
}
