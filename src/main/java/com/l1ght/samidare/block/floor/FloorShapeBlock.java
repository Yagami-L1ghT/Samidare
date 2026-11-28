package com.l1ght.samidare.block.floor;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Shape;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

public class FloorShapeBlock extends FacingBlock {
    public static final double[][] COPING = {Shape.b(0, 0, -1, 16, 2, 17)};
    public static final double[][] SKIRTING = {Shape.b(0, 0, 15, 16, 4, 16)};
    public static final double[][] END = {Shape.b(0, 0, 0, 16, 4, 16), Shape.b(0, 4, 4, 16, 8, 16), Shape.b(0, 4, 2, 16, 6, 4)};

    private final boolean wallMounted;

    public FloorShapeBlock(Properties p, boolean wallMounted, double[]... boxes) {
        super(p, boxes);
        this.wallMounted = wallMounted;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction f = c.getClickedFace();
        if (wallMounted && f.getAxis().isHorizontal()) return defaultBlockState().setValue(FACING, f);
        return super.getStateForPlacement(c);
    }
}
