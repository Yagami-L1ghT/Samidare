package com.l1ght.samidare.home;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.OCCUPIED;

import com.l1ght.samidare.block.FurnitureSeat;
import com.l1ght.samidare.tabletop.SurfaceActions;
import com.l1ght.samidare.tabletop.SurfaceDevices;
import com.l1ght.samidare.tabletop.SurfaceStore;
import com.l1ght.samidare.tabletop.TrayMove;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;

import java.util.List;

/** Hit zones use the same +Z front and sixteenths as the authoring files. */
final class HomeActions {
    static int initial(String id) {
        return switch (id) {
            case "footlight",
                            "room_heater",
                            "game_console",
                            "reading_floor_lamp",
                            "washi_sconce",
                            "vanity_mirror_cabinet",
                            "mirror_light" ->
                    1;
            case "wifi_router",
                            "air_purifier",
                            "bath_dryer",
                            "bath_controller",
                            "bedside_lamp",
                            "dehumidifier",
                            "unit_bath" ->
                    2;
            case "paper_pendant", "under_cabinet_light" -> 4;
            default -> 0;
        };
    }

    static void blocked(ServerPlayer player) {
        player.sendOverlayMessage(
                Component.translatable("tooltip.samidare.tabletop.blocked"));
    }

    private static int mask(String k, String a, String b) {
        return k.contains("_closed") ? 0 : k.endsWith(a) ? 1 : k.endsWith(b) ? 2 : 3;
    }

    private static String suffix(int mask, String a, String b) {
        return mask == 1 ? a : mask == 2 ? b : "";
    }

    private static String storage(String k, boolean wardrobe, boolean second, boolean interior) {
        var options =
                wardrobe
                        ? List.of("shirts", "uniform", "winter", "empty")
                        : List.of("porcelain", "indigo", "lacquer", "empty");
        String a = wardrobe ? "_left" : "_lower", b = wardrobe ? "_right" : "_upper";
        int doors = mask(k, a, b), fill = 0;
        for (int j = 1; j < options.size(); j++) if (k.contains("_" + options.get(j))) fill = j;
        if (interior && doors != 0) fill = (fill + 1) % 4;
        else doors ^= second ? 2 : 1;
        String prefix = k.split("_", 2)[0] + "_";
        return prefix
                + (doors == 0
                        ? fill == 0 ? "closed" : "closed_" + options.get(fill)
                        : options.get(fill) + suffix(doors, a, b));
    }

    private static int style(HomeBlock b, BlockState s, ServerLevel l, BlockPos p) {
        int m = b.mode(s);
        String k = b.key(s);
        return switch (b.id) {
            case "entry_chime",
                            "footlight",
                            "pullout_pantry",
                            "counter_water_filter",
                            "room_heater",
                            "game_console",
                            "home_telephone",
                            "washi_sconce",
                            "mirror_light",
                            "water_heater",
                            "shampoo_caddy",
                            "tatami_floor_chair" ->
                    (m + 2) % b.count();
            case "entry_wall_mirror",
                            "open_kitchen_shelves",
                            "media_wall",
                            "headboard",
                            "reading_floor_lamp",
                            "vanity_mirror_cabinet",
                            "detergent_shelf",
                            "dehumidifier",
                            "bath_wash_floor",
                            "mop_bucket" ->
                    (m + 4) % Math.min(8, b.count());
            case "kitchen_wall_cupboard", "glazed_cupboard", "fridge_surround", "towel_rail" ->
                    m >= 4 ? 2 : m ^ 2;
            case "induction_hob" -> m < 2 ? 2 : 0;
            case "waste_sorting_unit" -> m < 3 ? 3 : 0;
            case "dining_hutch", "wardrobe" -> k.startsWith("oak") ? 5 : 0;
            case "built_in_oven",
                            "dishwasher",
                            "domestic_range_hood",
                            "drip_coffee_maker",
                            "nightstand" ->
                    (m + 4) % 8;
            case "under_cabinet_light" -> m >= 8 ? (m == 8 ? 0 : 4) : m < 4 ? 8 : 9;
            case "rice_cooker" -> k.startsWith("lever") ? 5 : 0;
            case "pop_up_toaster" ->
                    b.index(
                            (k.startsWith("inox") ? "stoneware_" : "inox_")
                                    + k.substring(k.indexOf('_') + 1));
            case "microwave_oven",
                            "folding_room_divider",
                            "wifi_router",
                            "bedside_lamp",
                            "picture_rail",
                            "air_purifier",
                            "shower_curtain",
                            "bath_dryer",
                            "bath_controller",
                            "laundry_hamper" ->
                    (m % 6 + 3) % 6;
            case "electric_kettle", "carpet_tile" -> (m + 2) % 4;
            case "paper_pendant" -> m % 2 == 0 ? m + 1 : (m + 5) % 12;
            case "media_console" -> k.startsWith("oak") ? 8 : 0;
            case "modular_cubby_shelf" -> (m + 4) % 16;
            case "folding_futon" -> (m + 2) % 4;
            case "bunk_bed",
                            "bath_stool",
                            "wallpaper_panel",
                            "washer_drain_pan",
                            "toilet_roll_holder" ->
                    (m + 1) % b.count();
            case "unit_bath" -> m ^ 4;
            default -> -1;
        };
    }

    static void use(
            HomeBlock b,
            BlockState s,
            ServerLevel l,
            BlockPos hitPos,
            ServerPlayer user,
            BlockHitResult hit) {
        var p = b.anchorPos(s, hitPos);
        var f = s.getValue(FACING);
        var point = HomeBlock.local(s, hitPos, hit.getLocation());
        var c = b.cell(s);
        double x = point.x + 16 * c[0],
                y = point.y + 16 * c[1] - 16 * SurfaceDevices.offset(s, l, hitPos),
                z = point.z + 16 * c[2];
        boolean right = x >= 8, shift = user.isShiftKeyDown();
        int m = b.mode(s);
        String k = b.key(s);
        String prefix = k.split("_", 2)[0] + "_";
        if (b.id.equals("door_contact")) {
            HomePower.chooseDoor(b, s, l, p);
            return;
        }
        if (b.id.equals("entry_chime")) {
            if (!shift) {
                if ((m & 1) == 0) HomePower.chime(b, s, l, p);
                return;
            }
        }
        if (b.id.equals("serving_tray") && shift) {
            TrayMove.select(user, p, s);
            return;
        }
        if (b.id.equals("folding_futon") || b.id.equals("bunk_bed")) {
            if (!shift || b.id.equals("folding_futon") && c[2] == 1) {
                rest(b, s, l, p, user, shift);
                return;
            }
            for (var q : b.cells(s, p)) if (l.getBlockState(q).getValue(OCCUPIED)) return;
        }
        if (b.id.equals("tatami_floor_chair")
                && !l.getEntitiesOfClass(FurnitureSeat.class, new AABB(p)).isEmpty()) return;
        if (!shift && b.id.equals("tatami_floor_chair") && m % 2 == 0 && y < 4 && z > 3) {
            FurnitureSeat.sit(l, p, user, f, .16, .48);
            return;
        }
        if (!shift && b.id.equals("bath_stool")) {
            FurnitureSeat.sit(l, p, user, f, (m % 2 == 0 ? 5.5 : 8) / 16d, .5);
            return;
        }
        if (b.id.equals("robot_vacuum")) {
            HomePower.robot(b, s, l, p, true);
            return;
        }
        if (!shift
                && (b.id.equals("bath_controller")
                        || b.id.equals("water_heater")
                        || b.id.equals("game_console"))) {
            HomeLinks.activate(b, s, l, p, user);
            return;
        }
        if (b.id.equals("stick_vacuum")) {
            if (!shift) {
                if (l.destroyBlock(p, false, user) && !user.hasInfiniteMaterials()) {
                    var stack = new net.minecraft.world.item.ItemStack(b);
                    if (!user.addItem(stack)) user.drop(stack, false);
                }
                return;
            }
        }
        if (shift
                && HomePower.active(s)
                && (b.id.equals("bath_controller")
                        || b.id.equals("water_heater")
                        || b.id.equals("game_console"))) return;
        if (shift
                && ((b.id.equals("bath_controller") || b.id.equals("water_heater")) && y > 8
                        || b.id.equals("game_console") && !right)) {
            HomeLinks.select(b, l, p, user);
            return;
        }
        int next = shift ? style(b, s, l, p) : -1;
        if (shift && (b.id.equals("stick_vacuum") || b.id.equals("nightstand") && y < 4))
            next = m ^ 2;
        if (shift && b.id.equals("moving_carton")) return;
        if (b.id.equals("microwave_hutch")) return;
        if (!shift || next < 0)
            next =
                    switch (b.id) {
                        case "moving_carton" -> m ^ 1;
                        case "footlight",
                                        "pullout_pantry",
                                        "glazed_cupboard",
                                        "counter_water_filter",
                                        "electric_kettle",
                                        "tatami_floor_chair",
                                        "room_heater",
                                        "home_telephone",
                                        "nightstand",
                                        "washi_sconce",
                                        "mirror_light",
                                        "shampoo_caddy" ->
                                m ^ 1;
                        case "kitchen_wall_cupboard", "fridge_surround" -> {
                            if (b.id.equals("kitchen_wall_cupboard") && prefix.equals("ivory_"))
                                yield m ^ 1;
                            int opened =
                                    (!k.contains("_open") ? 0 : mask(k, "_left", "_right"))
                                            ^ (right ? 2 : 1);
                            yield b.index(
                                    prefix.substring(0, prefix.length() - 1)
                                            + (opened == 0
                                                    ? ""
                                                    : "_open" + suffix(opened, "_left", "_right")));
                        }
                        case "waste_sorting_unit" -> {
                            int start = m < 3 ? 0 : 3;
                            int selected =
                                    start
                                            + 1
                                            + Math.min(
                                                    start == 0 ? 1 : 2,
                                                    Math.max(
                                                            0,
                                                            (int) (x * (start == 0 ? 2 : 3) / 16)));
                            yield m == selected ? start : selected;
                        }
                        case "dining_hutch", "wardrobe" -> {
                            boolean wardrobe = b.id.equals("wardrobe");
                            yield b.index(
                                    storage(
                                            k,
                                            wardrobe,
                                            wardrobe ? right : c[1] > 0,
                                            z < 11 && x > 1.5 && x < 14.5));
                        }
                        case "induction_hob" -> m < 2 ? m ^ 1 : 2 + ((m - 2) ^ (right ? 2 : 1));
                        case "built_in_oven", "dishwasher" -> {
                            int r = m % 4;
                            yield m
                                    - r
                                    + switch (r) {
                                        case 0 -> y >= 10 ? 3 : 1;
                                        case 1 -> y > 3 && y < 10 ? 2 : 0;
                                        case 2 -> 1;
                                        default -> y >= 10 ? 0 : 1;
                                    };
                        }
                        case "microwave_oven" ->
                                m - m % 3 + (m % 3 == 1 ? 0 : x >= 10.75 ? m % 3 == 2 ? 0 : 2 : 1);
                        case "domestic_range_hood" -> m ^ (right ? 2 : 1);
                        case "under_cabinet_light" -> m >= 8 ? m ^ 1 : m ^ 4;
                        case "rice_cooker" -> {
                            boolean empty = k.endsWith("_empty"),
                                    open = k.endsWith("_rice") || k.equals(prefix + "empty");
                            String fill = empty ? "_empty" : "";
                            if (open)
                                yield b.index(
                                        prefix
                                                + (y >= 8 && z < 11 && z > 4
                                                        ? (empty ? "rice" : "empty")
                                                        : "idle" + fill));
                            yield b.index(
                                    prefix
                                            + (y > 6
                                                    ? (empty ? "empty" : "rice")
                                                    : (k.contains("cooking") ? "idle" : "cooking")
                                                            + fill));
                        }
                        case "drip_coffee_maker" ->
                                m - m % 4 + (y > 9 ? m % 4 == 3 ? 0 : 3 : m % 4 == 0 ? 1 : 0);
                        case "pop_up_toaster" -> {
                            if (y > 6 && !k.contains("down"))
                                yield b.index(prefix + (k.endsWith("empty") ? "popped" : "empty"));
                            yield b.index(
                                    prefix
                                            + (k.contains("down")
                                                    ? k.endsWith("empty") ? "empty" : "popped"
                                                    : k.endsWith("empty") ? "down_empty" : "down"));
                        }
                        case "serving_tray" -> m ^ 1;
                        case "media_console" ->
                                b.index(k.endsWith("_open") ? k.replace("_open", "") : k + "_open");
                        case "folding_room_divider", "shower_curtain" ->
                                m - m % 3 + (m % 3 == 0 ? right ? 2 : 1 : 0);
                        case "wifi_router", "bedside_lamp", "air_purifier", "bath_dryer" ->
                                m - m % 3 + (m + 1) % 3;
                        case "paper_pendant" -> m - m % 6 + (m + 2) % 6;
                        case "reading_floor_lamp" -> m ^ (y < 17 ? 2 : 1);
                        case "drawer_chest" -> {
                            int start = m < 4 ? 0 : 4;
                            int slot =
                                    start
                                            + 1
                                            + Math.clamp(
                                                    (int) ((y - 1.5) / 4.4), 0, start == 0 ? 2 : 4);
                            yield m == slot ? start : slot;
                        }
                        case "carpet_tile" -> m ^ 1;
                        case "wallpaper_panel", "washer_drain_pan" -> (m + 1) % b.count();
                        case "picture_rail" -> m - m % 3 + (m + 1) % 3;
                        case "bath_wash_floor" -> (m & ~3) + ((m + 2) & 3);
                        case "unit_bath" -> z < 16 ? m ^ 3 : m ^ 1;
                        case "vanity_mirror_cabinet" -> {
                            if (y < 3)
                                yield b.index(
                                        k.replace("_lit", "_swap")
                                                .replace("_off", "_lit")
                                                .replace("_swap", "_off"));
                            if (m < 4) yield m ^ 2;
                            int doors =
                                    (k.contains("open") ? mask(k, "_left", "_right") : 0)
                                            ^ (right ? 2 : 1);
                            yield b.index(
                                    "triple_"
                                            + (doors == 0 ? "" : "open_")
                                            + (k.contains("lit") ? "lit" : "off")
                                            + suffix(doors, "_left", "_right"));
                        }
                        case "towel_rail" -> m ^ 1;
                        case "toilet_roll_holder" -> m < 2 ? m ^ 1 : -1;
                        case "detergent_shelf" -> m - m % 4 + (m + 1) % 4;
                        case "laundry_hamper" -> m - m % 3 + (m + 1) % 3;
                        case "dehumidifier" ->
                                m
                                        - m % 4
                                        + (y < 7
                                                ? m % 4 == 3 ? 2 : 3
                                                : m % 4 == 2 ? 0 : m % 4 == 0 ? 1 : 2);
                        case "mop_bucket" -> m ^ (y > 5 ? 1 : 2);
                        default -> -1;
                    };
        if (next < 0 || next == m) return;
        var target = b.connected(b.with(s, next), l, p);
        if (b.id.equals("laundry_hamper") && y > 8 && Math.abs(x - 8) > 4)
            target = s.setValue(FACING, f.getClockWise());
        if (!change(b, s, l, p, target)) {
            blocked(user);
            return;
        }
        HomePower.started(b, target, l, p);
        l.playSound(
                null,
                p,
                b.id.equals("counter_water_filter")
                        ? SoundEvents.BUCKET_EMPTY
                        : SoundEvents.LEVER_CLICK,
                SoundSource.BLOCKS,
                .36f,
                b.mode(target) > m ? 1.15f : .85f);
    }

    static boolean change(HomeBlock b, BlockState s, ServerLevel l, BlockPos p, BlockState target) {
        var cells = b.cells(s, p);
        if (!b.isComplete(l, s, p) || !cells.equals(b.cells(target, p))) return false;
        var t = b.memberAt(target, 0);
        if ((b.id.equals("moving_carton") && b.mode(t) == 1
                        || b.id.equals("pop_up_toaster") && b.key(t).contains("down"))
                && !l.isEmptyBlock(p.above())) return false;
        for (int i = 0; i < cells.size(); i++) {
            var q = cells.get(i);
            var now = l.getBlockState(q);
            var next = b.memberAt(t, i);
            var tray =
                    now.is(com.l1ght.samidare.tabletop.Tabletop.SUPPORTS)
                            ? SurfaceStore.read(l, q, now)
                            : null;
            if (tray != null
                    && ((b.id.equals("towel_rail")
                                    || b.id.equals("toilet_roll_holder")
                                    || b.id.equals("induction_hob")
                                            && (b.mode(s) < 2) != (b.mode(t) < 2))
                            && b.mode(s) != b.mode(t))) return false;
            var a = now.getShape(l, q);
            var shape = next.getShape(l, q);
            if (shape == a) continue;
            var bounds = shape.bounds();
            var front = t.getValue(FACING);
            var near = q.relative(front);
            if (bounds.minX < 0 || bounds.minZ < 0 || bounds.maxX > 1 || bounds.maxZ > 1) {
                if (!l.hasChunkAt(near)) return false;
                var other = l.getBlockState(near);
                if (!other.isAir()
                        && Shapes.joinIsNotEmpty(
                                shape,
                                other.getCollisionShape(l, near)
                                        .move(front.getStepX(), 0, front.getStepZ()),
                                BooleanOp.AND)) return false;
            }
            if (!b.id.equals("shower_curtain")
                    && !l.isUnobstructed(
                            null,
                            Shapes.joinUnoptimized(shape, a, BooleanOp.ONLY_FIRST)
                                    .move(q.getX(), q.getY(), q.getZ()))) return false;
        }
        for (int i = 0; i < cells.size(); i++) {
            var q = cells.get(i);
            if (!b.memberMatches(l.getBlockState(q), s, q, p)) return false;
            var updated = b.memberAt(t, i);
            if (updated != l.getBlockState(q) && !l.setBlock(q, updated, Block.UPDATE_ALL))
                return false;
        }
        return true;
    }

    private record FoldRequest(
            net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> world,
            BlockPos head,
            BlockState state,
            long expires) {}

    private static final java.util.Map<ServerPlayer, FoldRequest> FOLDS =
            new java.util.WeakHashMap<>();

    private static boolean confirmRespawn(
            ServerPlayer user, ServerLevel l, BlockPos head, BlockState root) {
        var previous = FOLDS.remove(user);
        if (user.getRespawnConfig() == null || !head.equals(user.getRespawnConfig().respawnData().pos())
                || !l.dimension().equals(user.getRespawnConfig().respawnData().dimension())) return true;
        if (previous != null
                && previous.expires >= l.getGameTime()
                && previous.head.equals(head)
                && previous.world.equals(l.dimension())
                && previous.state == root) return true;
        FOLDS.put(
                user,
                new FoldRequest(l.dimension(), head.immutable(), root, l.getGameTime() + 100));
        user.sendOverlayMessage(Component.translatable("home.samidare.confirm_fold"));
        return false;
    }

    private static void rest(
            HomeBlock b, BlockState s, ServerLevel l, BlockPos p, ServerPlayer user, boolean fold) {
        var f = s.getValue(FACING);
        var head = p.above(b.cell(s)[1]);
        if (l.getBlockState(head).getValue(OCCUPIED)) {
            user.sendOverlayMessage(Component.translatable("block.minecraft.bed.occupied"));
            return;
        }
        if (b.id.equals("folding_futon") && (fold || b.key(s).endsWith("folded"))) {
            var foot = p.relative(f);
            boolean closing = !b.key(s).endsWith("folded");
            var next = b.memberAt(b.with(s, b.mode(s) ^ 1), 0);
            if (!l.hasChunkAt(foot)
                    || !l.mayInteract(user, foot)
                    || !l.getWorldBorder().isWithinBounds(foot)
                    || !user.mayUseItemAt(foot, Direction.UP, ItemStack.EMPTY)
                    || !l.getEntitiesOfClass(LivingEntity.class, new AABB(p).minmax(new AABB(foot)))
                            .isEmpty()
                    || !closing
                            && (!l.isEmptyBlock(foot)
                                    || !b.hasSupport(l, p, next)
                                    || SurfaceActions.overlaps(l, foot, b.memberAt(next, 1)))) {
                blocked(user);
                return;
            }
            if (closing && !confirmRespawn(user, l, p, l.getBlockState(p))) return;
            if (!l.setBlock(p, next, Block.UPDATE_CLIENTS)) return;
            if (!l.setBlock(
                    foot,
                    closing ? Blocks.AIR.defaultBlockState() : b.memberAt(next, 1),
                    Block.UPDATE_ALL)) l.setBlockAndUpdate(p, b.memberAt(s, 0));
            return;
        }
        if (!l.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.BED_RULE, head).canSetSpawn(l)) return;
        user.startSleepInBed(head)
                .ifLeft(
                        problem -> {
                            if (problem.message() != null)
                                user.sendOverlayMessage(problem.message());
                        });
    }

    private HomeActions() {}
}
