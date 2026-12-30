package com.l1ght.samidare.home;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

import com.l1ght.samidare.block.FurnitureSeat;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.tabletop.SurfaceStore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;

import java.util.*;

/** Event-only group controls. Transport, when available, is separate from these visual switches. */
final class DistrictActions {
    private static final int MAX_GROUPS = 12, MAX_CELLS = 64;

    private record Group(HomeBlock b, BlockState root, BlockPos pos) {}

    private record Change(BlockPos pos, BlockState before, BlockState after) {}

    private static BlockState loaded(ServerLevel level, BlockPos p) {
        var chunk = level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(p);
    }

    // A tall leaf swings outwards on its own side. The counter has a door only in column 0.
    // Only the handle, not the entire adjacent cell, needs clearance beyond the hinge.
    private static boolean coolerClear(ServerLevel world, BlockPos pos, HomeBlock b, BlockState state) {
        boolean tall = b.id.equals("district_reach_in");
        boolean right = b.cell(state)[0] != 0;
        if (!tall && (right || !b.id.equals("district_chilled_counter"))) return true;
        var front = state.getValue(FACING);
        var ahead = pos.relative(front);
        var obstacle = loaded(world, ahead);
        if (obstacle == null) return false;
        boolean upper = b.cell(state)[1] > 0;
        var collision = obstacle.getCollisionShape(world, ahead);
        if (!collision.isEmpty()) {
            // Coordinates relative to the cell in front, in the model's south-facing frame.
            double[][] leaf = tall
                    ? new double[][] {{right ? 14.5 : 0, upper ? 0 : 2, 0, right ? 16 : 1.5, upper ? 11 : 16, 14.5}}
                    : new double[][] {{5, 2, 0, 6.5, 14, 9.5}, {3.5, 5, 6.5, 5, 12, 8.5}};
            if (Shapes.joinIsNotEmpty(collision, Shape.unclipped(leaf, front.getOpposite()), BooleanOp.AND))
                return false;
        }
        if (!tall) return true;
        var side = ahead.relative(right ? front.getCounterClockWise() : front.getClockWise());
        var adjacent = loaded(world, side);
        if (adjacent == null) return false;
        var sideShape = adjacent.getCollisionShape(world, side);
        if (sideShape.isEmpty()) return true;
        double y = upper ? 1 : 7;
        var handle = Shape.unclipped(new double[][] {{right ? 0 : 14.5, y, 11.5, right ? 1.5 : 16, y + 7, 13.5}}, front.getOpposite());
        return !Shapes.joinIsNotEmpty(sideShape, handle, BooleanOp.AND);
    }

    // Four independent cells, not a group-wide 16-way door mask. In an old saved
    // pose 1, only x=0 was open; the other column must still look and act closed.
    private static InteractionResult fridge(HomeBlock b, BlockState s, ServerLevel world,
            BlockPos p, BlockPos origin, ServerPlayer user) {
        int openPose = 1 + b.cell(s)[0];
        boolean open = b.mode(s) != openPose;
        for (var q : b.cells(s, origin)) {
            var current = loaded(world, q);
            if (current == null || !b.memberMatches(current, s, q, origin) || !world.mayInteract(user, q))
                return InteractionResult.FAIL;
        }
        if (open && !coolerClear(world, p, b, s)) return InteractionResult.FAIL;
        if (loaded(world, p) != s || !world.setBlock(p, b.with(s, open ? openPose : 0),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) return InteractionResult.FAIL;
        world.playSound(null, p, open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE,
                SoundSource.BLOCKS, .42f, open ? 1.07f : .91f);
        return InteractionResult.CONSUME;
    }

    static InteractionResult use(
            HomeBlock b, BlockState s, Level level, BlockPos p, Player player) {
        var entry = b.district;
        if (Escalator.part(b.id)) return Escalator.control(b, s, level, p, player);
        if (b.count() == 1) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel world) || !(player instanceof ServerPlayer user))
            return InteractionResult.SUCCESS;
        if (!user.mayBuild() || user.isSpectator()) return InteractionResult.FAIL;
        var origin = b.anchorPos(s, p);
        if (entry.action().equals("fridge")) return fridge(b, s, world, p, origin, user);
        var front = s.getValue(FACING);
        boolean shift = user.isShiftKeyDown(), seat = entry.action().equals("seat");
        if (seat && !shift && (!b.id.equals("district_cinema_chair") || b.mode(s) == 0)) {
            if (!world.mayInteract(user, origin)) return InteractionResult.FAIL;
            double height =
                    switch (b.id) {
                        case "district_counter_stool" -> 11;
                        case "district_high_chair" -> 12;
                        default -> 8;
                    };
            return FurnitureSeat.sit(world, origin, user, front, height / 16, .5);
        }
        if (seat && !world.getEntitiesOfClass(FurnitureSeat.class, new AABB(origin)).isEmpty())
            return InteractionResult.FAIL;
        boolean slide = shift && b.id.equals("district_transom");
        boolean link = !slide && shift && !entry.link().isEmpty();
        boolean row =
                entry.link().equals("sash")
                        || entry.link().equals("shutter")
                        || entry.link().equals("privacy");
        // A plain click never traverses neighbours. Allocate the BFS only for linked actions.
        var queue = link ? new ArrayDeque<Group>() : null;
        var seen = link ? new HashSet<BlockPos>() : null;
        var changes = new ArrayList<Change>();
        var g = new Group(b, b.memberAt(s, 0), origin);
        if (link) seen.add(origin);
        int desired = slide ? b.mode(s) : 1 - b.mode(s), visited = 0;
        do {
            var block = g.b();
            var cells = block.cells(g.root(), g.pos());
            if (visited + cells.size() > MAX_CELLS) break;
            visited += cells.size();
            for (int i = 0; i < cells.size(); i++) {
                var pos = cells.get(i);
                var current = loaded(world, pos);
                if (current != block.memberAt(g.root(), i) || !world.mayInteract(user, pos))
                    return InteractionResult.FAIL;
                var next = slide ? current.setValue(Props.HANG, s.getValue(Props.HANG).next())
                                 : block.with(current, desired);
                if (next != current) {
                    if (desired == 1 && !coolerClear(world, pos, block, current)) return InteractionResult.FAIL;
                    if (block.district.action().equals("lift")
                            && (SurfaceStore.read(world, pos, current) != null
                                    || !world.isEmptyBlock(pos.above())))
                        return InteractionResult.FAIL;
                    var before = current.getCollisionShape(world, pos);
                    var after = next.getCollisionShape(world, pos);
                    if (block.id.equals("district_transom") && next.getValue(Props.HANG) == Props.Hang.OUTER
                            && block.mode(next) == 1 && block.cell(next)[1] == 1) {
                        var ahead = pos.relative(front);
                        var obstacle = loaded(world, ahead);
                        if (obstacle == null || Shapes.joinIsNotEmpty(after,
                                obstacle.getCollisionShape(world, ahead).move(front.getStepX(), 0, front.getStepZ()),
                                BooleanOp.AND)) return InteractionResult.FAIL;
                    }
                    if (before != after
                            && !world.isUnobstructed(
                                    null,
                                    Shapes.joinUnoptimized(after, before, BooleanOp.ONLY_FIRST)
                                            .move(pos.getX(), pos.getY(), pos.getZ())))
                        return InteractionResult.FAIL;
                    changes.add(new Change(pos, current, next));
                }
                if (!link || seen.size() >= MAX_GROUPS || pos.getY() != origin.getY()) continue;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    if (row && d.getAxis() == front.getAxis()) continue;
                    var q = pos.relative(d);
                    var state = loaded(world, q);
                    if (state == null
                            || !(state.getBlock() instanceof HomeBlock other)
                            || other.district == null
                            || other.count() != 2
                            || !entry.link().equals(other.district.link())) continue;
                    // A control cabinet belongs to the existing machine group, not to the cargo path.
                    // Validate its full footprint just as before. Only like-for-like paths may bend.
                    if (block == other && LinePorts.path(block.id)) {
                        if (!LinePorts.connects(world, pos, current, d, state)) continue;
                    } else if (block.id.equals("district_queue_post") && block == other) {
                        if (d.getAxis() == current.getValue(FACING).getAxis()
                                && d.getAxis() == state.getValue(FACING).getAxis()) continue;
                    } else if (state.getValue(FACING) != current.getValue(FACING)) continue;
                    var root = other.anchorPos(state, q);
                    if (root.getY() != origin.getY() || !seen.add(root)) continue;
                    queue.add(new Group(other, other.memberAt(state, 0), root));
                    if (seen.size() == MAX_GROUPS) break;
                }
            }
        } while (link && (g = queue.pollFirst()) != null);
        // Validate the whole connected set before writing. Avoid cascaded neighbour sweeps.
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int i = 0; i < changes.size(); i++) {
            var c = changes.get(i);
            if (loaded(world, c.pos()) != c.before()
                    || !world.setBlock(c.pos(), c.after(), flags)) {
                for (int j = i - 1; j >= 0; j--) {
                    var undo = changes.get(j);
                    if (loaded(world, undo.pos()) == undo.after())
                        world.setBlock(undo.pos(), undo.before(), flags);
                }
                return InteractionResult.FAIL;
            }
        }
        boolean door = !slide && (entry.action().equals("door") || entry.action().equals("hinge"));
        world.playSound(
                null,
                p,
                door
                        ? (desired == 1
                                ? SoundEvents.IRON_TRAPDOOR_OPEN
                                : SoundEvents.IRON_TRAPDOOR_CLOSE)
                        : SoundEvents.LEVER_CLICK,
                SoundSource.BLOCKS,
                .42f,
                desired == 1 ? 1.07f : .91f);
        return InteractionResult.CONSUME;
    }

    private DistrictActions() {}
}
