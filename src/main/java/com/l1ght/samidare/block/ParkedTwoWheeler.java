package com.l1ght.samidare.block;

import com.l1ght.samidare.placement.PlacementTurn;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One rigid two-wheeler: placement, collision and hit testing use the same eight-way frame. */
public abstract class ParkedTwoWheeler extends MultiBlock {
    // Straight: 0,1. Diagonal: 2,3,4,5 (right front, left front, right rear, left rear).
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 5);

    protected ParkedTwoWheeler(Properties properties, Property<?>... states) {
        super(properties, 1, 1, states);
        registerDefaultState(defaultBlockState().setValue(CELL, 0));
    }

    public static BlockState orient(BlockState state, boolean diagonal) {
        return state.setValue(CELL, diagonal ? 2 : 0);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return orient(super.getStateForPlacement(c), c.getPlayer() != null &&
                PlacementTurn.diagonal(c.getPlayer(), c.getHand(), c.getClickLocation()));
    }
    private static boolean diagonal(BlockState s) { return s.getValue(CELL) >= 2; }
    @Override public List<BlockPos> cells(Direction f, BlockPos p) { return List.of(p, p.relative(f.getOpposite())); }
    @Override public List<BlockPos> cells(BlockState s, BlockPos p) {
        Direction f = s.getValue(FACING);
        if (!diagonal(s)) return cells(f, p);
        BlockPos l = p.relative(f.getCounterClockWise());
        return List.of(p, l, p.relative(f.getOpposite()), l.relative(f.getOpposite()));
    }
    @Override public BlockState memberAt(BlockState s, int i) { return s.setValue(CELL, i + (diagonal(s) ? 2 : 0)); }
    @Override public BlockPos anchorPos(BlockState s, BlockPos p) {
        int i = s.getValue(CELL);
        Direction f = s.getValue(FACING);
        return i < 2 ? p.relative(f,i) : p.relative(f.getClockWise(), i & 1).relative(f,(i-2)/2);
    }
    @Override public boolean memberMatches(BlockState s, BlockState group, BlockPos p, BlockPos root) {
        return super.memberMatches(s, group, p, root) && diagonal(s) == diagonal(group);
    }
    @Override protected BlockState mirror(BlockState s, Mirror mirror) {
        if (mirror == Mirror.NONE) return s;
        Direction facing = mirror.mirror(s.getValue(FACING));
        if (!diagonal(s)) return s.setValue(FACING, facing);
        int cell = switch (s.getValue(CELL)) { case 3 -> 4; case 4 -> 3; default -> s.getValue(CELL); };
        return s.setValue(FACING,facing.getCounterClockWise()).setValue(CELL,cell);
    }
    @Override public boolean hasSupport(Level level, BlockPos root, BlockState s) {
        for (var p : cells(s,root)) {
            if (!level.hasChunkAt(p) || level.isOutsideBuildHeight(p.above()) ||
                    !level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP,SupportType.CENTER)) return false;
            var above = level.getBlockState(p.above());
            if (!above.isAir() && !above.getShape(level,p.above()).isEmpty()) return false;
        }
        return true;
    }

    protected static Vec3 centre(BlockState state, BlockPos root) {
        Direction facing = state.getValue(FACING);
        Vec3 centre = Vec3.atBottomCenterOf(root).relative(facing.getOpposite(), .5);
        return diagonal(state) ? centre.relative(facing.getCounterClockWise(), .5) : centre;
    }

    protected static Vec3 forward(BlockState state) {
        Direction facing = state.getValue(FACING);
        Vec3 forward = Vec3.atLowerCornerOf(facing.getUnitVec3i());
        return diagonal(state) ? forward.add(Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i())).normalize() : forward;
    }

    protected static VoxelShape clipped(BlockState s, List<double[]> boxes) {
        int cell = s.getValue(CELL);
        return Shape.clipped(boxes.toArray(double[][]::new),s.getValue(FACING),
                cell>=2 ? 16*(1-(cell&1)) : 0,0,cell>=2 ? 16*((cell-2)/2) : 16*cell);
    }
    protected static void add(List<double[]> boxes, int cell, double radius, double y, double z, double top, double end) {
        if (cell < 2) {
            boxes.add(Shape.b(8-radius,y,z,8+radius,top,end));
            return;
        }
        // Short, overlapping stairs for collision only. The visible model uses the original sloped faces.
        for (double start=z;start<end;start+=3) {
            double a=(start-16)/Math.sqrt(2), b=(Math.min(end,start+3)-16)/Math.sqrt(2), r=radius/Math.sqrt(2);
            boxes.add(Shape.b(16-b-r,y,16+a-r,16-a+r,top,16+b+r));
        }
    }
}
