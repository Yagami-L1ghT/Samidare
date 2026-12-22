package com.l1ght.samidare.tabletop;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

import com.l1ght.samidare.home.HomeBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Authoring-space shelves, snap points and close-clearance. Slot zero is always the legacy surface.
 */
public final class HomeSurfaces {
    static double[] top(HomeBlock b, BlockState s) {
        if (b.id.startsWith("district_")) return b.districtSurface(s);
        return switch (b.id) {
            case "pullout_pantry", "waste_sorting_unit", "built_in_oven", "dishwasher" ->
                    new double[] {0, 1, 16, 14.5, 15.7};
            case "open_kitchen_shelves" -> new double[] {1, .5, 15, 9.5, 9.5};
            case "serving_tray" -> new double[] {3, 3, 13, 13, .5};
            case "media_console" -> new double[] {.5, 0, 15.5, 11, 8};
            case "nightstand" -> new double[] {1, 1, 15, 13.5, 10.5};
            case "drawer_chest" ->
                    b.mode(s) < 4
                            ? new double[] {2, 0, 14, 12.5, 15.5}
                            : b.cell(s)[1] == 1 ? new double[] {2, 0, 14, 12.5, 8.5} : null;
            case "modular_cubby_shelf" -> new double[] {0, 0, 16, 9.5, 16};
            default -> null;
        };
    }

    // A worktop can share its column with its own screen or mirror. The two parts
    // must belong to the same assembly, not just be two blocks with the same ID.
    static boolean ownUpperPart(BlockState base, BlockState upper) {
        if (!(base.getBlock() instanceof HomeBlock b) || !upper.is(b)) return false;
        if (b.id.equals("microwave_hutch"))
            return b.mode(base) == 1 && b.colOf(base) == 0 && upper == b.memberAt(base, 1);
        if (!b.id.startsWith("district_") || base.getValue(FACING) != upper.getValue(FACING)
                || b.mode(base) != b.mode(upper)) return false;
        int[] lo = b.cell(base), hi = b.cell(upper);
        return lo[1] == 0 && hi[1] == 1 && lo[0] == hi[0] && lo[2] == hi[2];
    }

    static boolean sealed(BlockState s) {
        return s.getBlock() instanceof HomeBlock b
                && b.id.equals("glazed_cupboard")
                && b.mode(s) % 2 == 0;
    }

    public static boolean mount(BlockState base, String id) {
        return switch (id) {
            case "microwave_oven" ->
                    base.getBlock() instanceof HomeBlock b
                            && b.id.equals("microwave_hutch")
                            && b.mode(base) == 1
                            && b.colOf(base) == 0;
            case "bath_towel" ->
                    Tabletop.id(base).equals("towel_rail")
                            || Tabletop.id(base).equals("balcony_clothes_rack");
            case "tissue_roll" -> Tabletop.id(base).equals("toilet_roll_holder");
            case "school_satchel" -> Tabletop.id(base).equals("school_wall_hook");
            case "cleaning_mop" -> Tabletop.id(base).equals("mop_bucket");
            default -> id.startsWith("tabletop_photo_") && Tabletop.id(base).equals("picture_rail");
        };
    }

    private static SurfacePiece snap(
            String id, Direction model, double x, double z, int view, int slot) {
        var at =
                SurfaceGeometry.unrotate(
                        new Vec3(x, 0, z),
                        model.getAxis() == Direction.Axis.X ? model.getOpposite() : model);
        return SurfacePiece.at(id, (int) Math.round(at.x * 2), (int) Math.round(at.z * 2), model)
                .view(view)
                .slot(slot);
    }

    static SurfacePiece select(BlockState base, String id, Vec3 local, Direction look) {
        return select(base,id,local,look,false);
    }

    static SurfacePiece select(BlockState base, String id, Vec3 local, Direction look, boolean diagonal) {
        // A burner snaps the pivot, not the handle. Preserve the same eight yaws as the ghost.
        if (base.getBlock() instanceof HomeBlock stove && stove.id.equals("district_single_range")) {
            var pan = SurfacePiece.at(id, 16, 16, look.getOpposite()).slot(1);
            return diagonal ? pan.rotate() : pan;
        }
        var normal =
                SurfacePiece.at(
                        id,
                        (int) Math.round(local.x * 32),
                        (int) Math.round(local.z * 32),
                        look.getOpposite());
        if (diagonal) normal=normal.rotate();
        var front = base.getValue(FACING);
        var model = front.getOpposite();
        var q = SurfaceGeometry.unrotate(local.scale(16), model);
        if (mount(base, id))
            return switch (id) {
                case "microwave_oven" -> snap(id, model, 8, 8, 0, 1);
                case "bath_towel" -> {
                    boolean rack = Tabletop.id(base).equals("balcony_clothes_rack");
                    boolean near =
                            !rack
                                    && ((HomeBlock) base.getBlock()).mode(base) % 2 == 1
                                    && (q.z >= 4 || q.y < 12);
                    yield rack
                            ? snap(id, front, 8, 12, 1, 1)
                            : snap(id, model, 8, 8, near ? 2 : 1, near ? 2 : 1);
                }
                case "tissue_roll" -> {
                    boolean pair = ((HomeBlock) base.getBlock()).mode(base) == 2;
                    yield snap(
                            id,
                            model,
                            pair ? (q.x < 8 ? 4.5 : 11.5) : 8,
                            8,
                            1,
                            pair && q.x > 8 ? 2 : 1);
                }
                case "school_satchel" -> snap(id, model, 8, 6, 0, 1);
                case "cleaning_mop" -> snap(id, model, 8, 8, 0, 1);
                default -> snap(id, front, 8, 14, 0, 1);
            };
        if (base.getBlock() instanceof HomeBlock b) {
            return switch (b.id) {
                case "induction_hob" ->
                        snap(
                                id,
                                model,
                                b.mode(base) < 2 ? 8 : q.x < 8 ? 5 : 11,
                                7,
                                0,
                                q.x < 8 || b.mode(base) < 2 ? 1 : 2);
                case "open_kitchen_shelves" -> normal.slot(q.y > 6 ? 2 : 1);
                case "glazed_cupboard" -> normal.slot(q.y > 4 ? 2 : 1);
                case "modular_cubby_shelf" -> normal.slot(q.y > 14 ? 0 : q.y > 5 ? 2 : 1);
                case "microwave_hutch" -> normal.slot(1);
                default -> normal;
            };
        }
        return normal;
    }

    static double height(BlockState s, SurfacePiece p) {
        if (s.getBlock() instanceof HomeBlock stove && stove.id.equals("district_single_range")) {
            // Fixed burner, not a shelf. Do not accept unrelated props or a second pan.
            return p.slot() == 1 && p.x() == 16 && p.z() == 16
                    && (p.id().equals("district_frying_pan") || p.id().equals("district_wok")) ? 16 : -1;
        }
        if (p.slot() == 0) return SurfaceGeometry.height(s, p.footprint());
        if (mount(s, p.id()))
            return switch (p.id()) {
                case "microwave_oven" -> 11;
                case "bath_towel" -> p.base();
                case "tissue_roll" -> p.base();
                case "school_satchel", "cleaning_mop" -> 1;
                default ->
                        Math.max(
                                .25,
                                15
                                        - ((HomeBlock) s.getBlock()).mode(s) % 3 * 6
                                        - p.footprint().getYsize() * 16);
            };
        if (!(s.getBlock() instanceof HomeBlock b)) return -1;
        if (b.id.equals("induction_hob")) return p.id().equals("clay_hotpot") ? 1.75 : -1;
        var box = p.footprint();
        var f = s.getValue(FACING).getOpposite();
        var a = SurfaceGeometry.unrotate(new Vec3(box.minX * 16, 0, box.minZ * 16), f);
        var z = SurfaceGeometry.unrotate(new Vec3(box.maxX * 16, 0, box.maxZ * 16), f);
        double x0 = Math.min(a.x, z.x),
                x1 = Math.max(a.x, z.x),
                z0 = Math.min(a.z, z.z),
                z1 = Math.max(a.z, z.z),
                h = box.getYsize() * 16;
        if (x0 < 1 || x1 > 15 || z0 < .5 || z1 > 9.5) return -1;
        boolean high = p.slot() == 2;
        return switch (b.id) {
            case "open_kitchen_shelves" -> high ? 9.5 : h <= 7 ? 2 : -1;
            case "glazed_cupboard" -> z1 <= 7.875 && h <= (high ? 6.5 : 6) ? high ? 7 : .5 : -1;
            case "modular_cubby_shelf" ->
                    h > 6.5 || high && x1 > 7.5 && x0 < 8.5 ? -1 : high ? 8.5 : 1;
            case "microwave_hutch" -> h > 9 || b.cell(s)[1] != 0 ? -1 : b.mode(s) == 0 ? 1 : 11;
            default -> -1;
        };
    }

    private static boolean oven(SurfacePiece p) {
        return p.id().equals("microwave_oven");
    }

    static void scheduleOven(ServerLevel l, BlockPos pos, BlockState s, SurfacePiece p) {
        if (oven(p))
            com.l1ght.samidare.home.HomePower.restart(
                    l, pos, s.getBlock(), p.view() % 3 == 2 ? 80 : 0);
    }

    public static void finishOven(ServerLevel l, BlockPos pos, BlockState s) {
        var tray = SurfaceStore.read(l, pos, s);
        if (tray == null || !tray.editable()) return;
        for (int i = 0; i < tray.pieces.size(); i++) {
            var p = tray.pieces.get(i);
            if (!oven(p) || p.view() % 3 != 2) continue;
            var next = new java.util.ArrayList<>(tray.pieces);
            next.set(i, p.view(p.view() - 2));
            if (SurfaceStore.replace(l, pos, tray, tray.owner, next))
                l.playSound(
                        null,
                        pos,
                        net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP,
                        net.minecraft.sounds.SoundSource.BLOCKS,
                        .42f,
                        1.32f);
            return;
        }
    }

    static int use(SurfacePiece p, Vec3 local) {
        int v = p.view();
        return switch (p.id()) {
            case "microwave_oven" ->
                    v - v % 3 + (v % 3 == 1 ? 0 : local.x >= 10.75 ? v % 3 == 2 ? 0 : 2 : 1);
            case "bath_towel" -> (v + 3) % 6;
            case "tissue_roll" -> p.slot() == 0 ? (v + 3) % 6 : v % 3 == 1 ? v + 1 : v - 1;
            case "shoe_box" ->
                    local.x < 5.5
                            ? (v + 4) % 8
                            : v % 4 == 0
                                    ? v + 1
                                    : local.y <= 3.5 && local.z > 5
                                            ? v - v % 4 + 1 + (v % 4) % 3
                                            : v - v % 4;
            case "keyboard_mouse_set", "key_tray" ->
                    local.x > 6 && local.x < 10 ? (v + 2) % 4 : v ^ 1;
            case "linen_basket" ->
                    local.x < 3.25
                            ? (v + 7) % 14
                            : v % 7 != 6 && local.y > 2.5 && Math.abs(local.x - 8) < 4
                                    ? v - v % 7 + (v % 7 ^ 1)
                                    : v - v % 7 + (v % 7 >= 5 ? 0 : Math.min(6, v % 7 + 2));
            default -> (v + 1) % p.family().views().size();
        };
    }

    static SurfacePiece rotate(BlockState s, SurfacePiece p) {
        if (mount(s, p.id()))
            return p.id().equals("tissue_roll") || oven(p) ? p.view((p.view() + 3) % 6) : p;
        return p.rotate();
    }

    static void taken(ServerLevel level, BlockPos pos, BlockState s, SurfacePiece p) {
        if (oven(p)) com.l1ght.samidare.home.HomePower.restart(level, pos, s.getBlock(), 0);
        if (!(s.getBlock() instanceof HomeBlock b) || !b.id.equals("induction_hob")) return;
        int m = b.mode(s);
        int next = m < 2 ? 0 : 2 + ((m - 2) & ~(p.slot() == 1 ? 1 : 2));
        if (next != m) level.setBlockAndUpdate(pos, b.with(s, next));
    }

    private HomeSurfaces() {}
}
