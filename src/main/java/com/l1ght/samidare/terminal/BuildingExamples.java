package com.l1ght.samidare.terminal;

import static com.l1ght.samidare.block.FacingBlock.FACING;
import static com.l1ght.samidare.terminal.BuildExamples.item;
import static com.l1ght.samidare.terminal.BuildExamples.state;
import static net.minecraft.core.Direction.EAST;
import static net.minecraft.core.Direction.NORTH;
import static net.minecraft.core.Direction.SOUTH;
import static net.minecraft.core.Direction.WEST;

import com.l1ght.samidare.block.DownpipeBlock.Elbow;
import com.l1ght.samidare.block.FanBlock;
import com.l1ght.samidare.block.GroundLitterBlock.Material;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.block.RoofBlock;
import com.l1ght.samidare.city.CityFixtureBlock;
import com.l1ght.samidare.terminal.BuildExamples.Cell;
import com.l1ght.samidare.terminal.BuildExamples.Example;
import com.l1ght.samidare.terminal.BuildExamples.LitterLayers;
import com.l1ght.samidare.terminal.BuildExamples.Step;
import com.l1ght.samidare.terminal.KitExamples.Assembly;
import com.l1ght.samidare.urban.StreetBlock;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Indoor assemblies and small exterior details that can be built from individual catalog items. */
final class BuildingExamples {
    private static final String PLASTER = "residential_plaster_block";

    private BuildingExamples() {}

    static void addTo(List<Example> examples) {
        examples.add(exteriorStairs());
        for (String finish : List.of("solid", "rail", "slotted")) examples.add(balcony(finish));
        examples.add(windowGuard());
        examples.add(awningWall());
        examples.add(gableRoof());
        examples.add(verticalDrain());
        examples.add(horizontalDrain());
        examples.add(airConditioning("ac_bracket", false));
        examples.add(airConditioning("plinth_ac", true));
        examples.add(airConditioning("balcony_ac_plinth", false));
        examples.add(kitchen());
        examples.add(storeCheckout());
        examples.add(storeShelves());
        examples.add(cafe());
        examples.add(laundromat());
        examples.add(clinic());
        examples.add(classroom());
        examples.add(aeroLounge());
        examples.add(litter());
    }

    private static Example exteriorStairs() {
        String stair = "apartment_stair_core_run_low";
        String landing = "apartment_stair_core_platform";
        String column = "apartment_facade_column_block";
        String door = "apartment_metal_entry";
        var kit = new Assembly("apartment_exterior_stairs", "apartment_exterior_stairs", stair);
        kit.form(0, 0, 0, stair, "join_0", NORTH, "exterior_start");
        kit.form(0, 0, 1, stair, "high_join_0", NORTH, "bridge_next");
        kit.form(0, 1, 2, stair, "join_0", NORTH, "bridge_next");
        kit.form(0, 1, 3, stair, "high_join_0", NORTH, "bridge_next");
        kit.street(0, 0, 4, column, NORTH, "exterior_support");
        kit.place(0, 1, 4, PLASTER, "exterior_bearing");
        kit.place(0, 1, 5, PLASTER, "exterior_bearing");
        for (int x = -1; x <= 1; x++) {
            kit.place(x, 0, 6, PLASTER, "start");
            kit.place(x, 1, 6, PLASTER, "exterior_threshold");
        }
        kit.form(0, 2, 4, landing, "edge_0", NORTH, "exterior_landing");
        kit.form(0, 2, 5, landing, "edge_0", NORTH, "exterior_gallery");
        kit.place(0, 1, 7, PLASTER, "exterior_threshold");
        for (int x : new int[]{-1, 1}) {
            kit.place(x, 2, 6, PLASTER, "exterior_wall");
            kit.place(x, 3, 6, PLASTER, "exterior_wall");
        }
        kit.street(0, 2, 6, door, NORTH, "exterior_entry");
        StreetBlock entry = (StreetBlock) state(door).getBlock();
        kit.put(0, 2, 6, entry.state("open", NORTH), "exterior_open", FACING,
                Objects.requireNonNull(entry.getStateDefinition().getProperty("part")));
        return kit.finish(NORTH);
    }

    private static Example balcony(String finish) {
        String edge = "apartment_parapet_balcony_" + finish;
        String deck = "apartment_access_deck_rear";
        var kit = new Assembly("apartment_balcony_" + finish, "apartment_balcony", edge);
        for (int x = 0; x < 3; x++) {
            kit.place(x, 0, 1, PLASTER, "start");
            if (x == 2) kit.form(x, 1, 1, "apartment_access_deck_drain", "floor_drain", NORTH, "balcony_deck");
            else kit.form(x, 1, 1, deck, "floor_rear", NORTH, "balcony_deck");
        }
        for (int x = 0; x < 3; x++) {
            kit.form(x, 1, 0, edge, "floor_" + finish + "_solo", NORTH, x == 0 ? "balcony_edge" : "balcony_continue");
        }
        return kit.finish(NORTH);
    }

    private static Example windowGuard() {
        String window = "street_window_small_fixed_aluminium";
        String bars = "street_window_guard";
        var kit = new Assembly("apartment_window_guard", "apartment_window_guard", window);
        for (int x = -1; x < 2; x++) {
            kit.place(x, 0, 1, PLASTER, "start");
            if (x != 0) kit.place(x, 1, 1, PLASTER, "stack");
        }
        kit.street(0, 1, 1, window, NORTH, "window_opening");
        kit.street(0, 1, 0, bars, NORTH, "window_guard");
        kit.facing(0, 2, 1, "window_sill_head", NORTH, "window_hood");
        return kit.finish(NORTH);
    }

    private static Example awningWall() {
        String glass = "street_curtain_glass";
        String window = "street_curtain_awning";
        var kit = new Assembly("curtain_wall_vent", "curtain_wall_vent", window);
        for (int x = 0; x < 3; x++) {
            kit.street(x, 0, 0, glass, NORTH, x == 0 ? "align" : "join");
            kit.street(x, 1, 0, x == 1 ? window : glass, NORTH, x == 1 ? "window_insert" : "stack");
        }
        StreetBlock block = (StreetBlock) state(window).getBlock();
        kit.put(1, 1, 0, block.state("open", NORTH), "window_vent", FACING,
                Objects.requireNonNull(block.getStateDefinition().getProperty("part")));
        return kit.finish(NORTH);
    }

    private static Example gableRoof() {
        String eave = "kawara_silver_eave_low";
        String slope = "kawara_silver_slope_high";
        String ridge = "kawara_silver_ridge_high";
        var kit = new Assembly("kawara_gable", "kawara_gable", eave);
        for (int z = 1; z <= 3; z++) {
            kit.place(0, 0, z, PLASTER, "start");
            kit.place(1, 0, z, PLASTER, "join");
        }
        for (int x = 0; x < 2; x++) {
            kit.facing(x, 1, 0, eave, NORTH, "shrine_eave");
            kit.facing(x, 1, 4, eave, SOUTH, "shrine_eave");
            for (int z : new int[]{1, 3}) {
                Direction front = z == 1 ? NORTH : SOUTH;
                kit.facing(x, 1, z, slope, front, "roof_slope");
                kit.put(x, 1, z, state(slope).setValue(FACING, front).setValue(RoofBlock.FULL_WALL, true),
                        "roof_fill", FACING, RoofBlock.FULL_WALL);
            }
            kit.facing(x, 1, 2, ridge, NORTH, "shrine_ridge");
        }
        return kit.finish(NORTH);
    }

    private static Example verticalDrain() {
        String straight = "downpipe_straight";
        var kit = new Assembly("eaves_downpipe", "eaves_downpipe", straight);
        for (int y = 0; y <= 3; y++) kit.place(0, y, 1, PLASTER, y == 0 ? "start" : "stack");
        kit.place(-1, 3, 1, PLASTER, "join");
        kit.place(1, 3, 1, PLASTER, "join");
        kit.facing(0, 3, 0, "gutter_outlet", NORTH, "gutter_outlet");
        kit.facing(1, 3, 0, "gutter", NORTH, "gutter_run");
        kit.facing(-1, 3, 0, "gutter", NORTH, "gutter_run");
        kit.facing(0, 2, 0, straight, NORTH, "pipe_vertical");
        kit.facing(0, 1, 0, "downpipe_clamp", NORTH, "pipe_clamp");
        kit.facing(0, 0, 0, "downpipe_shoe", NORTH, "pipe_shoe");
        return kit.finish(NORTH);
    }

    private static Example horizontalDrain() {
        String tee = "downpipe_horizontal_tee";
        String straight = "downpipe_horizontal";
        var kit = new Assembly("downpipe_branch", "downpipe_branch", tee);
        kit.facing(0, 0, 0, tee, NORTH, "pipe_tee");
        kit.facing(1, 0, 0, "downpipe_horizontal_strapped", WEST, "pipe_socket");
        kit.facing(2, 0, 0, "downpipe_horizontal_reducer", WEST, "pipe_reducer");
        kit.facing(3, 0, 0, "downpipe_horizontal_narrow", WEST, "pipe_socket");
        kit.facing(-1, 0, 0, straight, EAST, "pipe_socket");
        kit.facing(-2, 0, 0, "downpipe_horizontal_end", EAST, "pipe_cap");
        kit.facing(0, 0, -1, straight, SOUTH, "pipe_socket");
        kit.put(0, 0, -2, state("downpipe_elbow").setValue(FACING, NORTH).setValue(Elbow.OUTLET, Elbow.Outlet.BACK),
                "pipe_elbow", FACING, Elbow.OUTLET, Elbow.INVERTED);
        kit.facing(0, 1, -2, "downpipe_joint", NORTH, "pipe_vertical");
        return kit.finish(NORTH);
    }

    private static Example airConditioning(String support, boolean low) {
        String unit = "air_conditioner_outdoor";
        var kit = new Assembly("outdoor_unit_" + support, "outdoor_unit", support);
        if (support.equals("ac_bracket")) {
            kit.place(0, 0, 1, PLASTER, "start");
            kit.place(0, 1, 1, PLASTER, "stack");
            kit.facing(0, 0, 0, support, NORTH, "wall_front");
        } else kit.facing(0, 0, 0, support, NORTH, "align");
        var fitted = state(unit).setValue(FACING, NORTH).setValue(FanBlock.Outdoor.ON_PLINTH, low);
        kit.put(0, 1, 0, fitted, "ac_mount", FACING, FanBlock.Outdoor.ON_PLINTH);
        return kit.finish(NORTH);
    }

    private static Example kitchen() {
        String cabinet = "kitchen_base_cabinet";
        var kit = new Assembly("kitchen_work_triangle", "kitchen_work_triangle", cabinet);
        kit.facing(0, 0, 0, cabinet, NORTH, "align");
        kit.facing(1, 0, 0, cabinet, NORTH, "join");
        kit.facing(1, 0, -1, cabinet, WEST, "cabinet_corner");
        kit.facing(-1, 0, 0, "kitchen_sink", NORTH, "kitchen_sink");
        kit.facing(1, 0, -2, "kitchen_stove", WEST, "kitchen_stove");
        kit.facing(-2, 0, 0, "refrigerator", NORTH, "align");
        return kit.finish(NORTH);
    }

    private static Example storeCheckout() {
        String counter = "konbini_counter";
        var kit = new Assembly("konbini_checkout", "konbini_checkout", counter);
        for (int x = 0; x < 3; x++) kit.facing(x, 0, 0, counter, NORTH, x == 0 ? "align" : "join");
        kit.facing(2, 0, -1, counter, WEST, "cabinet_corner");
        kit.facing(0, 1, 0, "konbini_register", NORTH, "counter_appliance");
        kit.facing(1, 1, 0, "konbini_hot_case", NORTH, "counter_appliance");
        kit.facing(2, 1, -1, "konbini_oden", WEST, "counter_appliance");
        return kit.finish(NORTH);
    }

    private static Example storeShelves() {
        String shelf = "konbini_shelf";
        var kit = new Assembly("konbini_stock_aisle", "konbini_stock_aisle", shelf);
        for (int x = 0; x < 3; x++) {
            kit.facing(x, 0, 0, shelf, NORTH, x == 0 ? "align" : "join");
            kit.facing(x, 0, 1, shelf, SOUTH, "shelf_aisle");
        }
        kit.facing(1, 0, 3, "konbini_cooler", SOUTH, "aisle_clearance");
        kit.facing(0, 0, 3, "konbini_cooler", SOUTH, "join");
        kit.put(1, 0, 0, state(shelf).setValue(FACING, NORTH).cycle(Props.GOODS), "shelf_stock", FACING, Props.GOODS);
        return kit.finish(SOUTH);
    }

    private static Example cafe() {
        var kit = new Assembly("cafe_service_counter", "cafe_service_counter", "cafe_espresso_machine");
        for (int x = 0; x < 4; x++) kit.facing(x, 0, 0, "konbini_counter", SOUTH, x == 0 ? "align" : "join");
        kit.facing(0, 1, 0, "cafe_coffee_grinder", SOUTH, "cafe_grinder");
        kit.facing(2, 1, 0, "cafe_espresso_machine", SOUTH, "cafe_espresso");
        kit.facing(3, 1, 0, "cafe_pastry_case", SOUTH, "counter_appliance");
        return kit.finish(SOUTH);
    }

    private static Example laundromat() {
        var kit = new Assembly("laundry_station", "laundry_station", "coin_laundry_stack");
        for (int x = 0; x < 2; x++) kit.facing(x, 0, 0, "coin_laundry_stack", NORTH, "laundry_access");
        for (int x = 2; x < 5; x++) kit.facing(x, 0, 0, "laundry_folding_table", NORTH, x == 2 ? "align" : "join");
        return kit.finish(NORTH);
    }

    private static Example clinic() {
        String curtain = "clinic_privacy_curtain";
        var kit = new Assembly("clinic_curtain_bay", "clinic_curtain_bay", curtain);
        for (int y = 0; y <= 2; y++) kit.place(0, y, 2, PLASTER, y == 0 ? "start" : "stack");
        kit.place(1, 2, 1, PLASTER, "curtain_ceiling");
        kit.place(2, 2, 1, PLASTER, "curtain_ceiling");
        kit.place(2, 2, 0, PLASTER, "curtain_ceiling");
        kit.facing(0, 0, 0, "hospital_nursing_bed", NORTH, "clinic_bed");
        kit.facing(0, 1, 1, "hospital_nurse_call", NORTH, "nurse_call");
        // The call panel needs a wall face, so the first curtain starts one cell to the east.
        kit.facing(1, 0, 1, curtain, NORTH, "curtain_mount");
        kit.facing(2, 0, 1, curtain, NORTH, "curtain_join");
        kit.facing(2, 0, 0, curtain, WEST, "curtain_turn");
        var closed = state(curtain).setValue(FACING, NORTH);
        var pose = Objects.requireNonNull(closed.getBlock().getStateDefinition().getProperty("pose"));
        var open = ((CityFixtureBlock) closed.getBlock()).withPose(closed, "open");
        kit.put(1, 0, 1, open, "curtain_open", FACING, pose);
        return kit.finish(NORTH);
    }

    private static Example classroom() {
        var kit = new Assembly("school_lab_workbench", "school_lab_workbench", "school_lab_bench");
        kit.facing(0, 0, 0, "school_lab_bench", NORTH, "lab_sink");
        kit.facing(-2, 0, 0, "school_student_desk_storage", NORTH, "align");
        kit.facing(-3, 0, 0, "school_student_desk", NORTH, "join");
        kit.facing(-2, 0, -1, "school_student_chair", SOUTH, "seat_work");
        kit.facing(-3, 0, -1, "school_student_chair", SOUTH, "seat_work");
        return kit.finish(NORTH);
    }

    private static Example aeroLounge() {
        var kit = new Assembly("aero_lounge_corner", "aero_lounge_corner", "aero_bar_corner");
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 4; z++) kit.place(x, 0, z, "aero_microcement", "join");
        }
        kit.facing(0, 1, 0, "aero_bar", NORTH, "align");
        kit.facing(1, 1, 0, "aero_bar_corner", NORTH, "aero_corner");
        kit.facing(1, 1, 1, "aero_bar", EAST, "aero_extension");
        kit.facing(0, 2, 0, "aero_soda_glass", NORTH, "counter_appliance");
        kit.facing(3, 1, 1, "aero_aquarium", NORTH, "aero_aquarium");
        kit.facing(2, 1, 3, "aero_drop_chair", NORTH, "aero_seat");
        for (int x = 3; x < 5; x++) kit.place(x, 1, 2, "aero_aurora_glass_blue_lavender", "aero_partition");
        kit.place(4, 1, 3, "aero_aurora_glass_blue_lavender", "turn");
        return kit.finish(NORTH);
    }

    private static Example litter() {
        var kit = new Assembly("mixed_leaf_litter", "mixed_leaf_litter", Material.GINKGO.id());
        litter(kit, 0, 0, "litter_first", Material.GINKGO);
        litter(kit, 1, 0, "litter_next", Material.MAPLE);
        litter(kit, 0, 1, "litter_next", Material.SAKURA);
        litter(kit, 0, 0, "litter_layer", Material.GINKGO, Material.SAKURA);
        litter(kit, 1, 0, "litter_layer", Material.MAPLE, Material.DRY_LEAF);
        litter(kit, 0, 0, "litter_layer", Material.GINKGO, Material.SAKURA, Material.MAPLE);
        return kit.finish(NORTH);
    }

    private static void litter(Assembly kit, int x, int z, String instruction, Material... layers) {
        var pos = new BlockPos(x, 0, z);
        var material = item(layers[layers.length - 1].id());
        kit.steps.add(new Step(pos, material, instruction, List.of(new Cell(pos, state(layers[0].id()))),
                List.of(), false, new LitterLayers(List.of(layers))));
    }
}
