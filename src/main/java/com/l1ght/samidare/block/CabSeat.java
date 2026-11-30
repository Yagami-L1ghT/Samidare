package com.l1ght.samidare.block;

import com.l1ght.samidare.Samidare;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class CabSeat {
    public static boolean isDriverSeat(String id) {
        return id.equals("shinkansen_s0_seat_cab") || id.equals("shinkansen_n700s_seat_cab");
    }

    public static boolean isDriverSeat(Block block) {
        var key = BuiltInRegistries.BLOCK.getKey(block);
        return key.getNamespace().equals(Samidare.MOD_ID) && isDriverSeat(key.getPath());
    }

    @Nullable
    public static Vec3 findExit(BlockGetter level, LivingEntity rider, BlockPos pos, BlockState seat,
            Predicate<Vec3> clearance) {
        Direction front = seat.getValue(FacingBlock.FACING);
        Vec3 center = Vec3.atBottomCenterOf(pos);
        List<AABB> obstacles = nearbyShapes(level, pos, true);
        for (Direction side : new Direction[] {front.getClockWise(), front.getCounterClockWise()}) {
            for (double back : new double[] {0, .18, .34, -.18}) {
                Vec3 columns = center.add(side.getStepX() * .72 - front.getStepX() * back, 0,
                        side.getStepZ() * .72 - front.getStepZ() * back);
                Vec3 exit = atFloor(obstacles, rider, columns);
                if (exit != null && clearance.test(exit)) return exit;
            }
        }
        for (Direction side : new Direction[] {front.getOpposite(), front}) {
            Vec3 exit = atFloor(obstacles, rider, center.relative(side, .94));
            if (exit != null && clearance.test(exit)) return exit;
        }
        return null;
    }

    static boolean hasHeadroom(BlockGetter level, BlockPos pos, AABB rider) {
        return nearbyShapes(level, pos, false).stream().noneMatch(rider::intersects);
    }

    private static List<AABB> nearbyShapes(BlockGetter level, BlockPos seat, boolean includeSeat) {
        // A Create carriage wraps the live level's chunks. Its block states are available in local coordinates.
        var boxes = new ArrayList<AABB>();
        for (BlockPos block : BlockPos.betweenClosed(seat.offset(-2, -1, -2), seat.offset(2, 2, 2))) {
            if (!includeSeat && block.equals(seat)) continue;
            var shape = level.getBlockState(block).getCollisionShape(level, block);
            var located = shape.move(block.getX(), block.getY(), block.getZ());
            boxes.addAll(located.toAabbs());
        }
        return boxes;
    }

    @Nullable
    private static Vec3 atFloor(List<AABB> obstacles, LivingEntity rider, Vec3 column) {
        // Sample the floor beneath this offset, including partial-height cab decks.
        var probe = new AABB(column.x - .02, column.y - .58, column.z - .02,
                column.x + .02, column.y + .24, column.z + .02);
        double floor = Double.NEGATIVE_INFINITY;
        for (AABB box : obstacles) {
            if (box.maxY <= probe.maxY && box.maxY > floor && box.intersects(probe)) floor = box.maxY;
        }
        if (!Double.isFinite(floor)) return null;
        Vec3 exit = new Vec3(column.x, floor, column.z);
        AABB standing = rider.getDimensions(Pose.STANDING).makeBoundingBox(exit);
        return obstacles.stream().anyMatch(standing::intersects) ? null : exit;
    }

    private CabSeat() {}
}
