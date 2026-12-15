package com.l1ght.samidare.block.konbini;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Shape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CountertopApplianceBlock extends FacingBlock {
    public enum Kind {
        REGISTER(
                Shape.b(4, 0, 9, 14.5, 2, 13.5),
                Shape.b(4.5, 1.3, 10.85, 10.5, 6.3, 13),
                Shape.b(10.8, 0, 6.9, 13.8, 6.2, 7.7),
                Shape.b(1, 0, 2.5, 3.8, 1.7, 5.5),
                Shape.b(5, 0, 4, 6.6, 2.35, 5.6)),
        HOT_CASE(Shape.b(1.5, 0, 3, 14.5, 6.6, 12.5)),
        ODEN(
                Shape.b(1, 0, 2, 15, 4.9, 14),
                Shape.b(1, 4.9, 13.6, 15, 7.5, 14));

        private final VoxelShape[] shapes = new VoxelShape[4];

        Kind(double[]... boxes) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                shapes[facing.get2DDataValue()] = Shape.of(boxes, facing, 0, 0);
            }
        }
    }

    private final VoxelShape[] shapes;

    public CountertopApplianceBlock(Properties properties, Kind kind) {
        super(properties);
        this.shapes = kind.shapes;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return com.l1ght.samidare.tabletop.SurfaceDevices.move(state,level,pos,shapes[state.getValue(FACING).get2DDataValue()]);
    }
}
