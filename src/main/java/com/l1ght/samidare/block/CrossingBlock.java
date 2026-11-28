package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class CrossingBlock extends FacingBlock implements EntityBlock {
    public static final int PERIOD = 600, LIGHT_END = 440, LOWER_START = 60, MOVE = 40, RAISE_START = 400, ARM_BLOCKS = 5;
    public final boolean barrier;

    public CrossingBlock(Properties properties, boolean barrier, double[]... boxes) {
        super(properties, boxes);
        this.barrier = barrier;
    }

    public static boolean active(long time) {
        return time % PERIOD < LIGHT_END;
    }

    public static float armDown(long time, float tick) {
        float t = time % PERIOD + tick;
        if (t < LOWER_START) return 0;
        if (t < LOWER_START + MOVE) return (t - LOWER_START) / MOVE;
        if (t < RAISE_START) return 1;
        if (t < RAISE_START + MOVE) return 1 - (t - RAISE_START) / MOVE;
        return 0;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    public static final class Entity extends BlockEntity {
        public Entity(BlockPos pos, BlockState state) {
            super(SamidareContent.CROSSING_BE.get(), pos, state);
        }
    }
}
