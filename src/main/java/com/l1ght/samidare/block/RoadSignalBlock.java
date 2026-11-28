package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class RoadSignalBlock extends SignalMountBlock implements EntityBlock {
    public static final int PERIOD = 800;
    public final boolean pedestrian;

    public RoadSignalBlock(Properties properties, boolean pedestrian, double[]... boxes) {
        super(properties, pedestrian, boxes);
        this.pedestrian = pedestrian;
    }

    public static int lamp(long time, Direction facing, boolean pedestrian) {
        int t = (int) ((time + (facing.getAxis() == Direction.Axis.X ? 400 : 0)) % PERIOD);
        if (!pedestrian) {
            if (t < 300) return 0;
            if (t < 360) return 1;
            return 2;
        }
        if (t < 260) return 0;
        if (t < 300) return t / 5 % 2 == 0 ? 0 : -1;
        return 1;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    public static final class Entity extends BlockEntity {
        public Entity(BlockPos pos, BlockState state) {
            super(SamidareContent.ROAD_SIGNAL_BE.get(), pos, state);
        }
    }
}
