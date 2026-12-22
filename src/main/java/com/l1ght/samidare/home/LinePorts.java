package com.l1ght.samidare.home;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import java.util.function.BiPredicate;
import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

/** Logical ports in world axes. The mesher, click propagation and freight all use the same rule. */
public final class LinePorts {
    public static final String ROLLER = "district_roller_line", SUSHI = "district_sushi_belt";
    public static BiPredicate<BlockState, Direction> beltEnd = (s, d) -> false;
    private LinePorts() {}

    public static BlockState read(BlockGetter world, BlockPos p) {
        if (world instanceof ServerLevel server) {
            var chunk = server.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
            return chunk == null ? null : chunk.getBlockState(p);
        }
        return world.getBlockState(p);
    }
    public static String id(BlockState s) {
        return s != null && s.getBlock() instanceof HomeBlock b ? b.id : "";
    }
    public static int bit(Direction d) { return 1 << d.get2DDataValue(); }
    public static boolean has(int mask, Direction d) { return (mask & bit(d)) != 0; }
    public static Direction first(int mask) { return Direction.from2DDataValue(Integer.numberOfTrailingZeros(mask)); }
    public static boolean corner(int mask) { return mask != 5 && mask != 10 && Integer.bitCount(mask) == 2; }
    public static boolean path(String id) { return ROLLER.equals(id) || SUSHI.equals(id); }

    // A main axis wins a T. A perpendicular neighbour must face into us, not run parallel.
    // No recursion, no chunk tickets. Also handles a 2x2 loop with alternating orientations.
    public static int ports(BlockGetter world, BlockPos p, BlockState s) {
        var front = s.getValue(FACING);
        int axis = bit(front.getClockWise()) | bit(front.getCounterClockWise());
        String kind = id(s);
        int ends = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState n = read(world, p.relative(d));
            if (n == null) continue;
            if (kind.equals(id(n)) && (has(axis,d) || n.getValue(FACING).getAxis() != d.getAxis())
                    || ROLLER.equals(kind) && beltEnd.test(n, d.getOpposite())) ends |= bit(d);
        }
        return corner(ends) ? ends : axis;
    }
    public static boolean connects(BlockGetter world, BlockPos p, BlockState s, Direction d, BlockState n) {
        return id(s).equals(id(n)) && has(ports(world,p,s), d)
                && has(ports(world,p.relative(d),n), d.getOpposite());
    }

    /** t is travel from the incoming edge. The swept centreline is reversible, including the ramps. */
    public static Vec3 point(BlockPos p, Direction from, Direction to, double t, boolean rampIn, boolean rampOut) {
        double a = .5 - t, b = 0;
        if (from != to.getOpposite()) {
            a = .5 * (1 - Math.sin(t * Math.PI / 2));
            b = .5 * (1 - Math.cos(t * Math.PI / 2));
        }
        double rise = Math.max(rampIn ? 1 - t*4 : 0, rampOut ? t*4 - 3 : 0);
        return Vec3.atBottomCenterOf(p).add(a*from.getStepX()+b*to.getStepX(),
                (11 + 2 * Math.max(0, rise))/16, a*from.getStepZ()+b*to.getStepZ());
    }
}
