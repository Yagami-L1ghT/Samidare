package com.l1ght.samidare.block;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

public final class TramDoorBlock extends DoorBlock {
    private final Set<ResourceLocation> sills;

    public TramDoorBlock(Properties properties, ResourceLocation... sills) {
        super(properties, new BlockSetType("samidare:tram", true, BlockSetType.IRON.soundType(),
                BlockSetType.IRON.doorClose(), BlockSetType.IRON.doorOpen(), BlockSetType.IRON.trapdoorClose(),
                BlockSetType.IRON.trapdoorOpen(), BlockSetType.IRON.pressurePlateClickOff(), BlockSetType.IRON.pressurePlateClickOn(),
                BlockSetType.IRON.buttonClickOff(), BlockSetType.IRON.buttonClickOn()));
        this.sills = Set.of(sills);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            // The car skirt includes a raised threshold rather than a full block top.
            BlockState support = level.getBlockState(pos.below());
            if (sills.contains(BuiltInRegistries.BLOCK.getKey(support.getBlock()))) return true;
        }
        return super.canSurvive(state, level, pos);
    }
}
