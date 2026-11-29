package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

public final class TramDoorBlock extends DoorBlock {
    private final ResourceLocation sill;

    public TramDoorBlock(Properties properties, ResourceLocation sill) {
        super(BlockSetType.COPPER, properties);
        this.sill = sill;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            // The car skirt includes a raised threshold rather than a full block top.
            BlockState support = level.getBlockState(pos.below());
            if (BuiltInRegistries.BLOCK.getKey(support.getBlock()).equals(sill)) return true;
        }
        return super.canSurvive(state, level, pos);
    }
}
