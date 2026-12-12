package com.l1ght.samidare.city;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

final class CityFixtureUses {
    private static final List<String> PASSIVE = List.of("laundry_folding_table", "park_sandbox", "park_slide",
            "park_climbing_bridge", "sports_basketball_hoop", "station_clock_double");
    private static final Set<String> FRONT_CONTROLS = Set.of("station_ticket_machine", "station_ic_recharge",
            "capsule_vending_machine", "arcade_claw_machine", "arcade_upright", "coin_laundry_stack",
            "ramen_ticket_machine", "cafe_espresso_machine", "apartment_parcel_locker", "fire_hose_cabinet");
    private record GateTick(long time, Set<BlockPos> visited) {}
    private static final Map<ServerLevel, GateTick> GATE_TICKS = new WeakHashMap<>();

    static InteractionResult use(CityFixtureBlock block, BlockState part, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        String id = block.spec().id();
        if (PASSIVE.contains(id) || player.isSpectator()) return InteractionResult.PASS;
        BlockPos root = block.anchorPos(part, pos);
        BlockState state = level.getBlockState(root);
        if (!state.is(block)) return InteractionResult.PASS;
        Direction front = state.getValue(CityFixtureBlock.FACING);
        Vec3 point = CityFixtures.local(hit.getLocation(), root, front);
        boolean alternate = player.isShiftKeyDown();
        if (FRONT_CONTROLS.contains(id) && hit.getDirection() != front) {
            // The top of a cabinet remains a tabletop; only its visible front is an operating surface.
            boolean open = block.pose(state).contains("open");
            if (!open || hit.getDirection() == Direction.UP || hit.getDirection() == Direction.DOWN
                    || hit.getDirection() == front.getOpposite()) return InteractionResult.PASS;
        }
        if (CityFixtureSeats.isSeat(block) && !alternate) {
            int seat = CityFixtureSeats.pick(block, state, level, root, point);
            if (seat >= 0) return CityFixtureSeats.sit(block, state, level, root, player, seat);
            if (!id.equals("hospital_nursing_bed")) return InteractionResult.PASS;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer server) || !player.mayBuild() || !level.mayInteract(player, root)
                || !block.isComplete(level, state, root)) return InteractionResult.FAIL;
        ServerLevel world = server.serverLevel();
        if (alternate && block.spec().editable()) {
            CityFixturePackets.open(server, root);
            return InteractionResult.CONSUME;
        }
        String current = block.pose(state);
        switch (id) {
            case "station_ticket_machine" -> {
                if (current.startsWith("issuing")) return InteractionResult.CONSUME;
                boolean screen = point.y >= 18.5 && point.y <= 26.3 && point.x >= 2.6 && point.x <= 13.4;
                if (screen && current.equals("idle")) set(block, world, root, state, "fares", 0);
                else if (screen && point.y > 23.3) set(block, world, root, state, "idle", 0);
                else set(block, world, root, state, current.equals("fares") && screen && point.x < 8 ? "issuing_240" : "issuing", 22);
            }
            case "station_ic_recharge" -> {
                if (current.equals("standby")) set(block, world, root, state, "reading", 10);
            }
            case "station_ic_reader" -> {
                if (alternate) set(block, world, root, state, current.equals("disabled") ? "ready" : "disabled", 0);
                else if (current.equals("ready")) {
                    set(block, world, root, state, "accepted", 10);
                    sound(world, root, SoundEvents.NOTE_BLOCK_PLING.value(), .30f, 1.75f);
                }
            }
            case "station_platform_gate" -> {
                if (!gates(block, world, root, state, player, hit.getDirection())) return InteractionResult.FAIL;
            }
            case "capsule_vending_machine" -> {
                if (alternate && !current.startsWith("turned")) {
                    set(block, world, root, state, current.equals("stocked") ? "empty" : "stocked", 0);
                } else if (current.equals("stocked")) {
                    set(block, world, root, state, point.y < 16 ? "turned_lower" : "turned_upper", 23);
                }
            }
            case "arcade_claw_machine" -> {
                if (alternate && (current.equals("ready") || current.equals("empty"))) {
                    set(block, world, root, state, current.equals("empty") ? "ready" : "empty", 0);
                } else if (current.equals("ready")) {
                    set(block, world, root, state, "lowered", 16);
                }
            }
            case "arcade_upright" -> {
                String next = alternate ? current.equals("off") ? "attract" : "off"
                        : current.equals("play") ? "attract" : "play";
                set(block, world, root, state, next, 0);
            }
            case "arcade_drum_duet" -> {
                if (alternate || point.z > 16) {
                    var data = block.data(world, root, state);
                    if (data != null) data.clearHits();
                    set(block, world, root, state, current.equals("idle") ? "playing" : "idle", 0);
                } else strike(block, world, root, state, point);
            }
            case "purikura_booth" -> {
                boolean open = current.equals("open") || current.equals("lit");
                boolean lit = current.endsWith("lit");
                boolean flash = alternate || point.x > 23.5 && point.y > 11;
                if (flash) {
                    set(block, world, root, state, open ? "lit" : "closed_lit", 24);
                    sound(world, root, SoundEvents.UI_BUTTON_CLICK.value(), .35f, 1.3f);
                } else {
                    set(block, world, root, state, open ? lit ? "closed_lit" : "closed" : lit ? "lit" : "open", 0);
                }
            }
            case "coin_laundry_stack" -> laundry(block, world, root, state, point, alternate);
            case "self_service_copier" -> {
                if (current.equals("busy")) return InteractionResult.CONSUME;
                if ((alternate || point.y < 23) && current.equals("ready")) set(block, world, root, state, "busy", 32);
                else toggleDoor(block, world, root, state, current.equals("cover_open") ? "ready" : "cover_open");
            }
            case "ramen_ticket_machine" -> {
                if (current.equals("issued")) return InteractionResult.CONSUME;
                if (alternate || current.equals("off")) set(block, world, root, state, current.equals("off") ? "lit" : "off", 0);
                else set(block, world, root, state, "issued", 24);
            }
            case "cafe_espresso_machine" -> {
                if (current.startsWith("brewing")) return InteractionResult.CONSUME;
                if (alternate || current.equals("off")) set(block, world, root, state, current.equals("off") ? "on" : "off", 0);
                else set(block, world, root, state, point.x >= 14 && point.x <= 18 ? "brewing"
                        : point.x < 16 ? "brewing_left" : "brewing_right", 45);
            }
            case "cafe_coffee_grinder" -> {
                if (current.equals("grinding")) return InteractionResult.CONSUME;
                if (alternate) set(block, world, root, state, current.equals("empty") ? "stocked" : "empty", 0);
                else if (current.equals("stocked")) set(block, world, root, state, "grinding", 22);
            }
            case "apartment_parcel_locker" -> {
                String next = current.equals("closed") ? alternate ? "parcel_loaded" : "parcel_open"
                        : alternate ? current.equals("parcel_loaded") ? "parcel_open" : "parcel_loaded" : "closed";
                toggleDoor(block, world, root, state, next);
            }
            case "apartment_video_intercom" -> {
                if (current.equals("idle")) {
                    set(block, world, root, state, "calling", 30);
                    sound(world, root, SoundEvents.BELL_BLOCK, .36f, 1.45f);
                }
            }
            case "fire_hose_cabinet" -> toggleDoor(block, world, root, state, current.equals("open") ? "closed" : "open");
            case "aed_wall_case" -> {
                boolean open = current.startsWith("open"), indicator = current.endsWith("indicator");
                boolean nextOpen = alternate ? open : !open;
                boolean nextLit = alternate ? !indicator : nextOpen;
                toggleDoor(block, world, root, state, nextOpen ? nextLit ? "open_indicator" : "open"
                        : nextLit ? "indicator" : "closed");
            }
            case "public_drinking_fountain" -> set(block, world, root, state, "flowing", 32);
            case "school_lab_bench" -> set(block, world, root, state, current.equals("idle") ? "flowing" : "idle", 0);
            case "hospital_nursing_bed" -> toggleDoor(block, world, root, state, current.equals("rails_up") ? "rails_down" : "rails_up");
            case "hospital_nurse_call" -> {
                if (current.equals("idle")) {
                    set(block, world, root, state, "calling", 18);
                    sound(world, root, SoundEvents.NOTE_BLOCK_PLING.value(), .35f, 1.3f);
                }
            }
            case "station_waiting_seat", "park_picnic_table", "park_swing", "park_seesaw", "park_spring_pony" -> {
                return InteractionResult.PASS;
            }
            default -> {
                var sequence = block.playablePoses();
                if (sequence.size() == 1) return InteractionResult.PASS;
                int next = (sequence.indexOf(current) + 1) % sequence.size();
                set(block, world, root, state, sequence.get(next), 0);
            }
        }
        return InteractionResult.CONSUME;
    }

    private static void toggleDoor(CityFixtureBlock block, ServerLevel world, BlockPos root, BlockState state, String pose) {
        if (block.pose(state).equals(pose)) return;
        if (!clearOfLiving(block, world, root, state, pose)) return;
        set(block, world, root, state, pose, 0);
        sound(world, root, SoundEvents.IRON_TRAPDOOR_CLOSE, .37f, 1.35f);
    }

    private static boolean clearOfLiving(CityFixtureBlock block, ServerLevel world, BlockPos root, BlockState state, String pose) {
        var positions = block.cells(state, root);
        for (int index = 0; index < positions.size(); index++) {
            BlockPos pos = positions.get(index);
            BlockState preview = block.memberAt(block.withPose(state, pose), index);
            var old = world.getBlockState(pos).getCollisionShape(world, pos, CollisionContext.empty());
            var fresh = preview.getCollisionShape(world, pos, CollisionContext.empty());
            var added = net.minecraft.world.phys.shapes.Shapes.joinUnoptimized(fresh, old, net.minecraft.world.phys.shapes.BooleanOp.ONLY_FIRST);
            for (var box : added.toAabbs()) {
                var target = box.move(pos);
                if (!world.getEntitiesOfClass(LivingEntity.class, target, e -> !e.isSpectator()).isEmpty()) return false;
                for (BlockPos check : BlockPos.betweenClosed(BlockPos.containing(target.minX + 1e-5, target.minY + 1e-5, target.minZ + 1e-5),
                        BlockPos.containing(target.maxX - 1e-5, target.maxY - 1e-5, target.maxZ - 1e-5))) {
                    if (positions.contains(check)) continue;
                    if (!world.hasChunkAt(check)) return false;
                    var neighbor = world.getBlockState(check).getCollisionShape(world, check);
                    for (var solid : neighbor.toAabbs()) if (solid.move(check).intersects(target)) return false;
                }
            }
        }
        return true;
    }

    private static void laundry(CityFixtureBlock block, ServerLevel world, BlockPos root, BlockState state, Vec3 point,
            boolean alternate) {
        String current = block.pose(state);
        int washer = unit(current, "washer"), dryer = unit(current, "dryer");
        boolean top = point.y >= 15.62;
        int unit = top ? dryer : washer;
        boolean controls = alternate || point.y - (top ? 14.7 : 0) > 12.75;
        int next = controls ? unit == 1 ? 1 : unit == 2 ? 0 : 2 : unit == 2 ? 2 : 1 - unit;
        int w = top ? washer : next, d = top ? next : dryer;
        String pose = w == 2 ? d == 2 ? "running" : d == 1 ? "washer_running_dryer_open" : "washer_running"
                : d == 2 ? w == 1 ? "dryer_running_washer_open" : "dryer_running"
                : w == 1 ? d == 1 ? "both_open" : "washer_open" : d == 1 ? "dryer_open" : "closed";
        if (next != unit) {
            if (!controls) toggleDoor(block, world, root, state, pose);
            else set(block, world, root, state, pose, 0);
        }
    }

    private static int unit(String pose, String unit) {
        if (pose.equals("running") || pose.contains(unit + "_running")) return 2;
        return pose.equals("both_open") || pose.contains(unit + "_open") ? 1 : 0;
    }

    static void strike(CityFixtureBlock block, ServerLevel world, BlockPos root, BlockState state, Vec3 local) {
        var data = block.data(world, root, state);
        if (data == null) return;
        int side = local.x < 16 ? 0 : 1;
        data.hit(side, world.getGameTime() + 7);
        drum(block, world, root, state, data);
        sound(world, root, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), .63f, side == 0 ? .9f : 1.15f);
    }

    private static void drum(CityFixtureBlock block, ServerLevel world, BlockPos root, BlockState state, CityFixtureEntity data) {
        long time = world.getGameTime();
        boolean left = data.leftHit() > time, right = data.rightHit() > time;
        String pose = left ? right ? "hit_both" : "hit_left" : right ? "hit_right" : "playing";
        long next = left && right ? Math.min(data.leftHit(), data.rightHit())
                : left ? data.leftHit() : right ? data.rightHit() : time;
        set(block, world, root, state, pose, (int) (next - time));
    }

    static void tick(CityFixtureBlock block, BlockState state, ServerLevel world, BlockPos root) {
        String current = block.pose(state);
        switch (block.spec().id()) {
            case "station_ticket_machine" -> {
                if (current.startsWith("issuing")) set(block, world, root, state, "idle", 0);
            }
            case "station_ic_recharge" -> {
                if (current.equals("reading")) set(block, world, root, state, "complete", 22);
                else reset(block, world, root, state, "complete", "standby");
            }
            case "station_ic_reader" -> reset(block, world, root, state, "accepted", "ready");
            case "station_platform_gate" -> gates(block, world, root, state, null, Direction.UP);
            case "capsule_vending_machine" -> {
                if (current.startsWith("turned")) set(block, world, root, state, "stocked", 0);
            }
            case "arcade_claw_machine" -> {
                if (current.equals("lowered")) set(block, world, root, state, "lifted", 20);
                else reset(block, world, root, state, "lifted", "ready");
            }
            case "arcade_drum_duet" -> {
                if (current.startsWith("hit_")) {
                    var data = block.data(world, root, state);
                    if (data != null) drum(block, world, root, state, data);
                }
            }
            case "purikura_booth" -> {
                if (current.endsWith("lit")) set(block, world, root, state, current.equals("lit") ? "open" : "closed", 0);
            }
            case "self_service_copier" -> reset(block, world, root, state, "busy", "ready");
            case "ramen_ticket_machine" -> reset(block, world, root, state, "issued", "lit");
            case "cafe_espresso_machine" -> {
                if (current.startsWith("brewing")) set(block, world, root, state, "on", 0);
            }
            case "cafe_coffee_grinder" -> reset(block, world, root, state, "grinding", "stocked");
            case "apartment_video_intercom", "hospital_nurse_call" -> reset(block, world, root, state, "calling", "idle");
            case "public_drinking_fountain" -> reset(block, world, root, state, "flowing", "idle");
            default -> {}
        }
    }

    private static void reset(CityFixtureBlock block, ServerLevel world, BlockPos root, BlockState state,
            String from, String to) {
        if (block.pose(state).equals(from)) set(block, world, root, state, to, 0);
    }

    private static void set(CityFixtureBlock block, ServerLevel world, BlockPos root, BlockState state, String pose,
            int duration) {
        String previous = block.pose(state);
        block.writePose(world, root, state, pose);
        if (block.spec().id().equals("arcade_claw_machine") && !previous.equals(pose)) {
            var data = block.data(world, root, state);
            if (data != null) data.transition(previous);
        }
        if (duration > 0) world.scheduleTick(root, block, duration);
    }

    static boolean gateAlreadyUpdated(ServerLevel level, BlockPos anchor) {
        var tick = GATE_TICKS.get(level);
        return tick != null && tick.time() == level.getGameTime() && tick.visited().contains(anchor);
    }

    private static boolean gates(CityFixtureBlock block, ServerLevel world, BlockPos root, BlockState state,
            Player player, Direction clickedFace) {
        boolean manual = player != null;
        if (!manual && gateAlreadyUpdated(world, root)) return true;
        Direction side = state.getValue(CityFixtureBlock.FACING).getClockWise();
        var row = new ArrayList<BlockPos>();
        row.add(root);
        extendRow(block, world, root, state, row, side);
        extendRow(block, world, root, state, row, side.getOpposite());
        var parts = new ArrayList<BlockPos>(row.size() * block.w * block.h);
        for (var anchor : row) parts.addAll(block.cells(world.getBlockState(anchor), anchor));
        if (manual) {
            for (var pos : parts) {
                if (!world.mayInteract(player, pos)
                        || !player.mayUseItemAt(pos, clickedFace, player.getMainHandItem())) return false;
            }
        } else {
            long now = world.getGameTime();
            var tick = GATE_TICKS.compute(world, (level, previous) -> previous != null && previous.time() == now
                    ? previous : new GateTick(now, new HashSet<>()));
            tick.visited().addAll(row);
        }
        boolean power = row.stream().map(world::getBlockState).anyMatch(s -> s.getValue(CityFixtureBlock.POWERED));
        boolean supplied = parts.stream().anyMatch(world::hasNeighborSignal);
        boolean consistent = row.stream().allMatch(p -> world.getBlockState(p).getValue(CityFixtureBlock.POWERED) == supplied);
        boolean anyOpen = row.stream().anyMatch(p -> block.pose(world.getBlockState(p)).equals("open"));
        boolean allOpen = row.stream().allMatch(p -> block.pose(world.getBlockState(p)).equals("open"));
        if (!manual && consistent && anyOpen == allOpen) return true;
        boolean open = supplied || !power && (manual ? !block.pose(state).equals("open") : anyOpen);
        String pose = open ? "open" : "closed";
        if (!open && row.stream().anyMatch(p -> !clearOfLiving(block, world, p, world.getBlockState(p), pose))) {
            if (!manual) world.scheduleTick(root, block, 5);
            return !manual;
        }
        for (BlockPos cell : parts) {
            var old = world.getBlockState(cell);
            var next = block.withPose(old, pose).setValue(CityFixtureBlock.POWERED, supplied);
            if (next != old) world.setBlock(cell, next, Block.UPDATE_CLIENTS);
        }
        sound(world, root, open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, .45f, 1.1f);
        return true;
    }

    private static void extendRow(CityFixtureBlock block, ServerLevel world, BlockPos root, BlockState state,
            List<BlockPos> row, Direction side) {
        for (BlockPos p = root.relative(side, block.spec().width()); world.hasChunkAt(p);
                p = p.relative(side, block.spec().width())) {
            BlockState neighbor = world.getBlockState(p);
            if (!neighbor.is(block) || block.part(neighbor) != 0 || state.getValue(CityFixtureBlock.FACING) != neighbor.getValue(CityFixtureBlock.FACING)
                    || !block.isComplete(world, neighbor, p)) return;
            row.add(p);
        }
    }

    private static void sound(ServerLevel world, BlockPos at, SoundEvent sound, float volume, float pitch) {
        world.playSound(null, at, sound, SoundSource.BLOCKS, volume, pitch);
    }

    private CityFixtureUses() {}
}
