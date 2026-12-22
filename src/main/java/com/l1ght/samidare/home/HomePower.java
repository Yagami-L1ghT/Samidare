package com.l1ght.samidare.home;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

import com.l1ght.samidare.block.ShowerBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Timed demos wake only while running. Lamps and contacts react to edges, never scan a room. */
public final class HomePower {
    static int light(String id, String k, int part) {
        if (id.equals("reading_floor_lamp")) return part == 1 && k.endsWith("_on") ? 14 : 0;
        if (part != 0) return 0;
        return switch (id) {
            case "footlight" -> k.endsWith("lit") ? 7 : 0;
            case "mirror_light", "vanity_mirror_cabinet", "domestic_range_hood" ->
                    k.endsWith("lit") || k.endsWith("both") ? 12 : 0;
            case "under_cabinet_light", "washi_sconce" -> k.endsWith("_on") ? 13 : 0;
            case "paper_pendant", "bedside_lamp" ->
                    k.endsWith("lit") ? 14 : k.endsWith("night") ? 5 : 0;
            case "microwave_oven", "built_in_oven" -> k.endsWith("running") ? 7 : 0;
            case "induction_hob" -> k.endsWith("0") ? 0 : 4;
            case "room_heater" -> k.endsWith("lit") ? 6 : 0;
            case "water_heater", "electric_kettle", "rice_cooker", "game_console" ->
                    k.endsWith("heat") || k.endsWith("_on") || k.contains("cooking") ? 3 : 0;
            default -> 0;
        };
    }

    public static boolean active(BlockState s) {
        if (!(s.getBlock() instanceof HomeBlock b)) return false;
        var k = b.key(s);
        return k.endsWith("_on") || k.endsWith("_filling") || k.endsWith("_heat");
    }

    static void ding(ServerLevel l, BlockPos p) {
        l.playSound(null, p, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, .42f, 1.32f);
    }

    static void chime(HomeBlock b, BlockState s, ServerLevel l, BlockPos p) {
        l.setBlockAndUpdate(p, b.with(s, b.mode(s) + 1));
        ding(l, p);
        l.scheduleTick(p, b, 7);
    }

    // Only lamps with a manual override and the telephone need one bit of edge memory.
    static boolean tracksSignal(String id) {
        return switch (id) {
            case "footlight",
                            "mirror_light",
                            "under_cabinet_light",
                            "paper_pendant",
                            "washi_sconce",
                            "home_telephone" ->
                    true;
            default -> false;
        };
    }

    private static boolean input(String id) {
        return tracksSignal(id) || id.equals("door_contact") || id.equals("bath_wash_floor");
    }

    static void placed(HomeBlock b, BlockState s, ServerLevel l, BlockPos p) {
        if (input(b.id) && (!tracksSignal(b.id) || l.hasNeighborSignal(p))) l.scheduleTick(p, b, 1);
    }

    static void neighbor(HomeBlock b, BlockState s, ServerLevel l, BlockPos p, BlockPos from) {
        if (!input(b.id)) return;
        if (b.id.equals("footlight")) {
            boolean on = l.hasNeighborSignal(p);
            if (s.getValue(BlockStateProperties.POWERED) == on) return;
            var next = s.setValue(BlockStateProperties.POWERED, on);
            if (on) next = b.with(next, b.mode(s) & ~1);
            l.setBlockAndUpdate(p, next);
            restart(l, p, b, on ? 0 : 60);
        } else l.scheduleTick(p, b, 1);
    }

    private static boolean door(BlockState s) {
        return s.hasProperty(BlockStateProperties.OPEN)
                && (s.getBlock() instanceof DoorBlock
                        || com.l1ght.samidare.tabletop.Tabletop.id(s).contains("door"));
    }

    private static void contact(HomeBlock b, BlockState s, ServerLevel l, BlockPos p) {
        var mem = HomeLinks.at(l, p);
        if (mem == null) return;
        if (mem.target != null && l.hasChunkAt(mem.target) && !door(l.getBlockState(mem.target))) {
            mem.target = null;
            mem.setChanged();
        }
        if (mem.target == null) {
            var f = s.getValue(FACING);
            for (var side :
                    new Direction[] {
                        Direction.DOWN,
                        f.getCounterClockWise(),
                        f.getClockWise(),
                        f.getOpposite(),
                        f,
                        Direction.UP
                    }) {
                var q = p.relative(side);
                if (l.hasChunkAt(q) && door(l.getBlockState(q))) {
                    mem.target = q;
                    mem.setChanged();
                    break;
                }
            }
        }
        if (mem.target != null && !l.hasChunkAt(mem.target)) return;
        var d = mem.target == null ? null : l.getBlockState(mem.target);
        boolean on = d != null && door(d) && d.getValue(BlockStateProperties.OPEN);
        if ((b.mode(s) >= 2) != on) l.setBlockAndUpdate(p, b.with(s, b.mode(s) ^ 2));
    }

    static void chooseDoor(HomeBlock b, BlockState s, ServerLevel l, BlockPos p) {
        var mem = HomeLinks.at(l, p);
        if (mem == null) return;
        var sides = Direction.values();
        int start =
                mem.target == null
                        ? 0
                        : 1
                                + Direction.getNearest(
                                                mem.target.getX() - p.getX(),
                                                mem.target.getY() - p.getY(),
                                                mem.target.getZ() - p.getZ())
                                        .ordinal();
        for (int i = 0; i < sides.length; i++) {
            var near = p.relative(sides[(start + i) % sides.length]);
            if (l.hasChunkAt(near) && door(l.getBlockState(near))) {
                mem.target = near;
                mem.setChanged();
                break;
            }
        }
        contact(b, s, l, p);
    }

    static void wet(HomeBlock b, BlockState s, ServerLevel l, BlockPos p, BlockState above) {
        if ((b.mode(s) % 2 == 1) != spray(above)) l.scheduleTick(p, b, 1);
    }

    private static boolean spray(BlockState s) {
        return s.getBlock() instanceof ShowerBlock && s.getValue(BlockStateProperties.LIT);
    }

    private static void inputTick(HomeBlock b, BlockState s, ServerLevel l, BlockPos p) {
        if (b.id.equals("door_contact")) {
            contact(b, s, l, p);
            return;
        }
        if (b.id.equals("bath_wash_floor")) {
            boolean wet = false;
            for (int up = 1; up <= 3; up++) {
                var above = l.getBlockState(p.above(up));
                if (spray(above)) {
                    wet = true;
                    break;
                }
                if (!above.isAir()) break;
            }
            if (wet != (b.mode(s) % 2 == 1)) l.setBlockAndUpdate(p, b.with(s, b.mode(s) ^ 1));
            return;
        }
        boolean on = l.hasNeighborSignal(p);
        int m = b.mode(s);
        if (b.id.equals("footlight")) {
            if (on != s.getValue(BlockStateProperties.POWERED)) neighbor(b, s, l, p, p);
            else if (!on && m % 2 == 0) l.setBlockAndUpdate(p, b.with(s, m + 1));
            return;
        }
        if (s.getValue(BlockStateProperties.POWERED) == on) return;
        if (b.id.equals("home_telephone")) {
            l.setBlockAndUpdate(p, s.setValue(BlockStateProperties.POWERED, on));
            if (on && m % 2 == 0) ding(l, p);
            return;
        }
        int next =
                switch (b.id) {
                    case "under_cabinet_light" -> m >= 8 ? on ? 8 : 9 : m % 4 + (on ? 0 : 4);
                    case "paper_pendant" -> m - m % 6 + m % 2 + (on ? 0 : 4);
                    default -> m - m % 2 + (on ? 0 : 1);
                };
        l.setBlockAndUpdate(p, b.with(s, next).setValue(BlockStateProperties.POWERED, on));
    }

    // A second scheduleTick does not replace an earlier scheduled tick. Only inspect the
    // local queue if this exact position already has a job; all other jobs are untouched.
    public static void restart(ServerLevel l, BlockPos p, Block block, int delay) {
        var chunk = l.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
        if (chunk == null) return;
        if (chunk.getBlockTicks() instanceof net.minecraft.world.ticks.LevelChunkTicks<Block> queue
                && queue.hasScheduledTick(p, block)) {
            queue.removeIf(t -> t.type() == block && t.pos().equals(p));
            chunk.setUnsaved(true);
        }
        if (delay > 0) l.scheduleTick(p, block, delay);
    }

    static void started(HomeBlock b, BlockState s, ServerLevel l, BlockPos p) {
        String k = b.key(s);
        int delay =
                switch (b.id) {
                    case "microwave_oven", "built_in_oven", "dishwasher" ->
                            k.endsWith("running") ? 80 : 0;
                    case "counter_water_filter" -> k.endsWith("flow") ? 100 : 0;
                    case "drip_coffee_maker" -> k.endsWith("drip") ? 64 : 0;
                    case "rice_cooker" -> k.contains("cooking") ? 80 : 0;
                    case "electric_kettle" -> k.endsWith("_on") ? 60 : 0;
                    case "pop_up_toaster" -> k.contains("down") ? 45 : 0;
                    case "footlight" -> 0;
                    default -> -1;
                };
        if (delay >= 0) restart(l, p, b, delay);
    }

    static void tick(HomeBlock b, BlockState s, ServerLevel l, BlockPos p) {
        if (input(b.id)) {
            inputTick(b, s, l, p);
            return;
        }
        String k = b.key(s);
        if (b.id.equals("robot_vacuum")) {
            robot(b, s, l, p, false);
            return;
        }
        if (b.id.equals("water_heater") || b.id.equals("bath_controller")) {
            HomeLinks.finish(l, p);
            return;
        }
        String next =
                switch (b.id) {
                    case "entry_chime" -> k.replace("_pressed", "");
                    case "counter_water_filter" -> k.replace("_flow", "");
                    case "microwave_oven" -> k.replace("running", "idle");
                    case "built_in_oven", "dishwasher" -> k.replace("running", "closed");
                    case "rice_cooker" -> k.replace("cooking", "warm");
                    case "drip_coffee_maker" -> k.replace("drip", "full");
                    case "electric_kettle" -> k.replace("_on", "");
                    case "pop_up_toaster" ->
                            k.replace("down_empty", "empty").replace("down", "popped");
                    default -> k;
                };
        if (k.equals(next)) return;
        l.setBlockAndUpdate(p, b.with(s, next));
        if (b.id.equals("counter_water_filter")) return;
        if (b.id.equals("entry_chime")
                || b.id.equals("electric_kettle")
                || b.id.equals("pop_up_toaster"))
            l.playSound(
                    null,
                    p,
                    b.id.equals("entry_chime")
                            ? SoundEvents.EXPERIENCE_ORB_PICKUP
                            : SoundEvents.LEVER_CLICK,
                    SoundSource.BLOCKS,
                    .45f,
                    .86f);
        else ding(l, p);
    }

    // The dock always owns the one item. Movement is a bounded offset, not a dropped item or a new
    // block.
    static void robot(HomeBlock b, BlockState s, ServerLevel l, BlockPos p, boolean click) {
        var m = HomeLinks.at(l, p);
        if (m == null) return;
        if (click && b.mode(s) == 0) {
            m.travel = 0;
            m.returning = false;
            m.stamp = l.getGameTime();
            l.setBlockAndUpdate(p, b.with(s, 1));
            m.sync();
            l.scheduleTick(p, b, 5);
            return;
        }
        if (b.mode(s) != 1) return;
        if (click) {
            m.returning = true;
            m.sync();
            return;
        }
        if (m.travel >= 12) m.returning = true;
        var f = s.getValue(FACING);
        var next = p.relative(f, (m.travel + 4) / 4);
        if (!m.returning
                && (!l.hasChunkAt(next)
                        || !l.getWorldBorder().isWithinBounds(next)
                        || !l.getBlockState(next.below())
                                .isFaceSturdy(l, next.below(), Direction.UP)
                        || !l.getBlockState(next).getCollisionShape(l, next).isEmpty()
                        || !l.getFluidState(next).isEmpty())) m.returning = true;
        if (m.returning && m.travel > 4) {
            var back = p.relative(f, (m.travel - 1) / 4);
            // If the return path disappears, recall the visual instead of moving through a wall.
            if (!l.hasChunkAt(back)
                    || !l.getBlockState(back).getCollisionShape(l, back).isEmpty()
                    || !l.getBlockState(back.below()).isFaceSturdy(l, back.below(), Direction.UP)
                    || !l.getFluidState(back).isEmpty()) m.travel = 1;
        }
        m.travel += m.returning ? -1 : 1;
        m.stamp = l.getGameTime();
        if (m.travel <= 0) {
            m.travel = 0;
            m.returning = false;
            l.setBlockAndUpdate(p, b.with(s, 0));
        } else l.scheduleTick(p, b, 5);
        m.sync();
    }

    private HomePower() {}
}
