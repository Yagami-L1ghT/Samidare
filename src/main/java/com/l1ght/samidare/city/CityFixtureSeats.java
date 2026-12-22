package com.l1ght.samidare.city;

import com.l1ght.samidare.block.FurnitureSeat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CityFixtureSeats {
    public static boolean isSeat(CityFixtureBlock block) {
        return switch (block.spec().id()) {
            case "station_waiting_seat", "park_picnic_table", "kotatsu_table", "park_swing",
                    "park_seesaw", "park_spring_pony", "hospital_nursing_bed" -> true;
            default -> false;
        };
    }

    static int pick(CityFixtureBlock block, BlockState state, Level level, BlockPos anchor, Vec3 hit) {
        return switch (block.spec().id()) {
            case "park_picnic_table" -> hit.z < 9.5 ? (hit.x < 16 ? 0 : 1)
                    : hit.z > 22.5 ? (hit.x < 16 ? 2 : 3) : -1;
            case "kotatsu_table" -> {
                double x = hit.x - 16, z = hit.z - 16;
                if (hit.y >= 10.4) yield -1;
                if (Math.abs(x) > Math.abs(z)) yield x > 0 ? 1 : 3;
                yield z > 0 ? 2 : 0;
            }
            case "park_swing" -> seatNear(block, state, level, anchor, hit, 2, 5.9, 2.5, 5.2);
            case "park_seesaw" -> seatNear(block, state, level, anchor, hit, 2, 4.5, 2.5, 4.1);
            case "park_spring_pony" -> seatNear(block, state, level, anchor, hit, 1, 4.1, 2.6, 3.9);
            case "station_waiting_seat" -> seatNear(block, state, level, anchor, hit, 1, 6.4, 1.9, 5.1);
            case "hospital_nursing_bed" -> hit.y < 7 || hit.x < 2 || hit.x > 14 ? -1 : 0;
            default -> 0;
        };
    }

    private static int seatNear(CityFixtureBlock block, BlockState state, Level level, BlockPos anchor, Vec3 hit,
            int slots, double halfWidth, double height, double halfDepth) {
        for (int slot = 0; slot < slots; slot++) {
            var contact = CityFixtures.local(position(block, level, anchor, state, slot), anchor, state.getValue(CityFixtureBlock.FACING));
            if (Math.abs(hit.x - contact.x) <= halfWidth && Math.abs(hit.y - contact.y) <= height
                    && Math.abs(hit.z - contact.z) <= halfDepth) return slot;
        }
        return -1;
    }

    public static InteractionResult sit(CityFixtureBlock block, BlockState state, Level level, BlockPos anchor, Player player, int slot) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!block.isComplete(level, state, anchor) || player.isPassenger() || player.isSleeping()) return InteractionResult.FAIL;
        if (block.spec().id().equals("hospital_nursing_bed")) {
            return lieDown(block, state, (ServerLevel) level, anchor, player);
        }
        Direction front = state.getValue(CityFixtureBlock.FACING);
        Direction seatFront = switch (block.spec().id()) {
            case "park_picnic_table" -> slot < 2 ? front.getOpposite() : front;
            case "kotatsu_table" -> switch (slot) {
                case 0 -> front.getOpposite();
                case 1 -> front.getCounterClockWise();
                case 2 -> front;
                default -> front.getClockWise();
            };
            case "park_seesaw" -> slot == 0 ? front.getClockWise() : front.getCounterClockWise();
            default -> front;
        };
        return FurnitureSeat.sitAt(level, anchor, player, seatFront, slot, position(block, level, anchor, state, slot));
    }

    private static InteractionResult lieDown(CityFixtureBlock block, BlockState state, ServerLevel level,
            BlockPos anchor, Player player) {
        BlockPos head = anchor.relative(state.getValue(CityFixtureBlock.FACING).getOpposite());
        boolean taken = level.players().stream().anyMatch(other -> other.isSleeping()
                && other.getSleepingPos().filter(head::equals).isPresent());
        Vec3 position = sleepingPosition(level, head, player);
        if (position == null) return InteractionResult.FAIL;
        if (taken || !level.noCollision(player, player.getDimensions(Pose.SLEEPING).makeBoundingBox(position))) {
            return InteractionResult.FAIL;
        }
        player.startSleeping(head);
        return InteractionResult.CONSUME;
    }

    public static Vec3 sleepingPosition(Level level, BlockPos head, LivingEntity entity) {
        var state = level.getBlockState(head);
        if (!(state.getBlock() instanceof CityFixtureBlock block) || !block.isBed(state, level, head, entity)) return null;
        var front = state.getValue(CityFixtureBlock.FACING);
        var anchor = block.anchorPos(state, head);
        var surface = block.spec().pivot(block.pose(state), "lying_center");
        // Vanilla shifts the renderer toward the foot before rotating the player onto the mattress.
        double along = entity.getEyeHeight(Pose.STANDING) - .1 - .938 * entity.getScale();
        return CityFixtures.world(surface.add(0, 2.02 * entity.getScale(), along * bedLengthScale(entity) * 16), anchor, front);
    }

    public static float bedLengthScale(LivingEntity sleeper) {
        // The player silhouette is 30 pixels long. There are 25 pixels between the mattress ends.
        return Math.min(1f, 25f / (30f * sleeper.getScale()));
    }

    public static Vec3 position(CityFixtureBlock block, Level level, BlockPos anchor, BlockState state, int slot) {
        var data = block.data(level, anchor, state);
        return position(block, anchor, state, slot, data == null ? 0 : data.seats(), level.getGameTime());
    }

    public static Vec3 position(CityFixtureBlock block, BlockPos anchor, BlockState state, int slot, int seats, double time) {
        var spec = block.spec();
        String pose = block.modelPose(state);
        Vec3 local = switch (spec.id()) {
            case "station_waiting_seat" -> spec.pivot("single", "seat");
            case "park_picnic_table" -> {
                Vec3 bench = spec.pivot("single", slot < 2 ? "north_seating" : "south_seating");
                yield bench.add(slot % 2 == 0 ? -8 : 8, 0, 0);
            }
            case "kotatsu_table" -> spec.pivot(block.pose(state), new String[]{"north_seat","east_seat","south_seat","west_seat"}[slot]);
            case "park_swing" -> {
                String group = slot == 0 ? "Suspension left" : "Suspension right";
                Vec3 axis = spec.pivot(pose, group);
                Vec3 contact = spec.pivot(pose, group + " seat");
                if (contact.equals(Vec3.ZERO)) contact = new Vec3(axis.x,6.22,axis.z);
                yield turnX(contact, axis, swingAngle(seats, slot, time));
            }
            case "park_seesaw" -> turnZ(new Vec3(slot == 0 ? 5.7 : 42.3, 8.49,8),
                    spec.pivot("level", "Rocker beam axis"), seesawAngle(seats, time));
            case "park_spring_pony" -> turnX(new Vec3(8,9.27,9.4),
                    spec.pivot("rest", "Spring bending center"), ponyAngle(seats, time));
            default -> Vec3.ZERO;
        };
        return CityFixtures.world(local, anchor, state.getValue(CityFixtureBlock.FACING));
    }

    public static float swingAngle(int mask, int slot, double time) {
        return (mask & (1 << slot)) == 0 ? 0 : (float) (17 * Math.sin(time * .115 + slot * 1.3));
    }

    public static float seesawAngle(int mask, double time) {
        return switch (mask) {
            case 1 -> 11;
            case 2 -> -11;
            case 3 -> (float) (10 * Math.sin(time * .10));
            default -> 0;
        };
    }

    public static float ponyAngle(int mask, double time) {
        return mask == 0 ? 0 : (float) (9.5 * Math.sin(time * .19));
    }

    private static Vec3 turnX(Vec3 point, Vec3 pivot, double angle) {
        angle = Math.toRadians(angle);
        double y = point.y - pivot.y, z = point.z - pivot.z;
        return new Vec3(point.x, pivot.y + Math.cos(angle) * y - Math.sin(angle) * z,
                pivot.z + Math.sin(angle) * y + Math.cos(angle) * z);
    }

    private static Vec3 turnZ(Vec3 point, Vec3 pivot, double angle) {
        angle = Math.toRadians(angle);
        double x = point.x - pivot.x, y = point.y - pivot.y;
        return new Vec3(pivot.x + Math.cos(angle) * x - Math.sin(angle) * y,
                pivot.y + Math.sin(angle) * x + Math.cos(angle) * y, point.z);
    }

    public static Vec3 findExit(Level level, CityFixtureBlock block, BlockPos anchor, BlockState state, LivingEntity rider) {
        var all = new HashSet<>(block.cells(state, anchor));
        var available = new HashSet<BlockPos>();
        for (BlockPos p : all) {
            if (p.getY() != anchor.getY()) continue;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos cell = p.relative(side);
                if (!all.contains(cell)) available.add(cell);
            }
        }
        var points = new ArrayList<>(available);
        points.sort(Comparator.comparingDouble(p -> Vec3.atBottomCenterOf(p).distanceToSqr(rider.position())));
        var stand = rider.getDimensions(Pose.STANDING);
        for (int dy : new int[] {0, 1, -1, 2}) {
            for (BlockPos p : points) {
                BlockPos candidate = p.above(dy);
                if (!level.hasChunkAt(candidate)) continue;
                double floor = level.getBlockFloorHeight(candidate);
                if (!Double.isFinite(floor) || floor >= 1) continue;
                Vec3 exit = Vec3.atBottomCenterOf(candidate).add(0,floor,0);
                if (level.noCollision(rider, stand.makeBoundingBox(exit))) return exit;
            }
        }
        return null;
    }

    private CityFixtureSeats() {}
}
