package com.l1ght.samidare.compat.create;

import com.l1ght.samidare.home.*;
import com.simibubi.create.content.kinetics.belt.*;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import static com.l1ght.samidare.home.LinePorts.*;
import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

/** Optional Create boundary. Nothing in the furniture or cargo classes links to Create. */
public final class RollerBridge implements RollerCargo.Drive {
    public static final int LIMIT = 64;
    public static void install() {
        LinePorts.beltEnd = RollerBridge::end;
        RollerCargo.drive = new RollerBridge();
    }
    public static boolean end(BlockState s, Direction out) {
        if (s == null || !(s.getBlock() instanceof BeltBlock) || s.getValue(BeltBlock.SLOPE) != BeltSlope.HORIZONTAL) return false;
        Direction along = s.getValue(FACING);
        return switch (s.getValue(BeltBlock.PART)) {
            case START -> along.getOpposite() == out;
            case END -> along == out;
            default -> false;
        };
    }
    public static DirectBeltInputBehaviour receiver(BeltBlockEntity source, BlockPos p) {
        var level = source.getLevel();
        if (level == null || source.getBlockState().getValue(BeltBlock.SLOPE) != BeltSlope.HORIZONTAL) return null;
        BlockState state = read(level,p);
        if (state != null && !ROLLER.equals(id(state))) return null;
        // Claim the end even while stopped: Create must hold its own item, not eject it.
        return new DirectBeltInputBehaviour(source).setInsertionHandler((transported, travel, simulate) -> {
            if (!(level instanceof ServerLevel world) || state == null || source.getMovementFacing() != travel
                    || source.getSpeed() == 0) return transported.stack;
            return RollerCargo.accept(world,p,travel,transported.stack,simulate);
        });
    }

    private static BeltBlockEntity terminal(Level l, BlockPos p, Direction face) {
        if (!end(read(l,p),face) || !(l.getBlockEntity(p) instanceof BeltBlockEntity be)
                || read(l,be.getController()) == null || !(l.getBlockEntity(be.getController()) instanceof BeltBlockEntity drive)
                || l instanceof ServerLevel server && (!server.isPositionEntityTicking(p) || !server.isPositionEntityTicking(be.getController()))
                || !drive.isController() || be.isRemoved() || drive.isRemoved() || drive.beltLength < 2
                || drive.getBlockState().getValue(BeltBlock.SLOPE) != BeltSlope.HORIZONTAL
                || !drive.getBlockPos().relative(drive.getBlockState().getValue(FACING),
                        be.getBlockState().getValue(BeltBlock.PART) == BeltPart.START ? 0 : drive.beltLength - 1).equals(p)) return null;
        return drive;
    }
    private record Arm(BeltBlockEntity drive, Direction outward) {}
    private record Cell(BlockPos p, Direction from, Direction to) {}
    private static Arm walk(Level world, BlockPos start, Direction d, Deque<Cell> path, boolean left) {
        var pos = start;
        while (true) {
            pos = pos.relative(d);
            var n = read(world,pos);
            if (n == null || world instanceof ServerLevel server && !server.isPositionEntityTicking(pos)) return null;
            if (!ROLLER.equals(id(n))) {
                var controller = terminal(world,pos,d.getOpposite());
                return controller == null ? null : new Arm(controller,d);
            }
            if (path.size() >= LIMIT || pos.equals(start) || ((HomeBlock)n.getBlock()).mode(n) != 1) return null;
            int ports = ports(world,pos,n);
            Direction in = d.getOpposite();
            if (!has(ports,in)) return null;
            d = first(ports ^ bit(in));
            if (left) path.addFirst(new Cell(pos,d,in));
            else path.addLast(new Cell(pos,in,d));
        }
    }
    // Per game tick, per level, at most one walk per occupied line. No idle-world manager.
    private static final class Frame {
        long tick = Long.MIN_VALUE;
        final Map<BlockPos,RollerCargo.Step> steps = new HashMap<>();
    }
    private final Map<ServerLevel,Frame> frames = new WeakHashMap<>();
    @Override public void invalidate(ServerLevel world) {
        var frame = frames.get(world);
        if (frame != null) frame.steps.clear();
    }
    @Override public RollerCargo.Step step(ServerLevel world, BlockPos pos) {
        Frame frame = frames.computeIfAbsent(world,k -> new Frame());
        if (frame.tick != world.getGameTime()) { frame.tick = world.getGameTime(); frame.steps.clear(); }
        if (!frame.steps.containsKey(pos)) trace(world,pos,frame.steps);
        return frame.steps.get(pos);
    }
    @Override public void trace(Level world, BlockPos pos, Map<BlockPos,RollerCargo.Step> out) {
        BlockState state = read(world,pos);
        if (!ROLLER.equals(id(state)) || ((HomeBlock)state.getBlock()).mode(state) != 1
                || world instanceof ServerLevel server && !server.isPositionEntityTicking(pos)) { out.put(pos,null); return; }
        int mask = ports(world,pos,state);
        Direction a = first(mask), b = first(mask ^ bit(a));
        var path = new ArrayDeque<Cell>();
        path.add(new Cell(pos.immutable(),a,b));
        Arm left = walk(world,pos,a,path,true), right = walk(world,pos,b,path,false);
        float speed = left == null || right == null ? 0 : Math.min(Math.abs(left.drive.getBeltMovementSpeed()),Math.abs(right.drive.getBeltMovementSpeed()));
        boolean reverse = left != null && left.drive.getMovementFacing() == left.outward;
        if (!(speed > 0) || !Float.isFinite(speed) || reverse == (right.drive.getMovementFacing() == right.outward)) {
            for (var c : path) out.put(c.p,null);
            return;
        }
        speed = Math.min(speed,.7f);
        for (var c : path) out.put(c.p, new RollerCargo.Step(reverse ? c.to : c.from, reverse ? c.from : c.to,
                speed, c == (reverse ? path.getLast() : path.getFirst()), c == (reverse ? path.getFirst() : path.getLast())));
    }
    @Override public ItemStack offer(ServerLevel world, BlockPos p, Direction travel, ItemStack stack) {
        BeltBlockEntity controller = terminal(world,p,travel.getOpposite());
        if (controller == null || controller.getSpeed() == 0 || controller.getMovementFacing() != travel) return stack;
        var receiver = BlockEntityBehaviour.get(world,p,DirectBeltInputBehaviour.TYPE);
        if (receiver == null || !receiver.canInsertFromSide(travel)) return stack;
        var inventory = (Commit) controller.getInventory();
        if (inventory == null) return stack;
        int mark = inventory.samidare$pending();
        ItemStack rest = receiver.handleInsertion(stack,travel,false);
        // Create queues insertions until its next tick, but serializes only committed items.
        // Commit only this insertion, outside of Create's iterator, before retiring the cargo.
        if (inventory.samidare$commit(mark)) controller.notifyUpdate();
        return rest;
    }
    public interface Commit {
        int samidare$pending();
        boolean samidare$commit(int mark);
    }
}
