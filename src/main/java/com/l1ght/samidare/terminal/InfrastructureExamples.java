package com.l1ght.samidare.terminal;

import static com.l1ght.samidare.block.FacingBlock.FACING;
import static com.l1ght.samidare.terminal.BuildExamples.state;
import static net.minecraft.core.Direction.EAST;
import static net.minecraft.core.Direction.NORTH;
import static net.minecraft.core.Direction.SOUTH;
import static net.minecraft.core.Direction.WEST;

import com.l1ght.samidare.city.CityFixtureBlock;
import com.l1ght.samidare.terminal.BuildExamples.Example;
import com.l1ght.samidare.terminal.KitExamples.Assembly;
import java.util.List;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Reusable details for streets, railways and larger outdoor builds. */
final class InfrastructureExamples {
    private InfrastructureExamples() {}

    static void addTo(List<Example> examples) {
        examples.add(steelBridge());
        examples.add(catenary());
        examples.add(junction());
        examples.add(railCrossing());
        examples.add(platformGates());
        examples.add(poleWires());
        examples.add(serviceDrop());
        examples.add(roadsideDrain());
        examples.add(wBeam());
        examples.add(scaffoldTie());
        examples.add(worksiteScreen());
        examples.add(playground());
    }

    private static Example steelBridge() {
        String girder = "viaduct_plate_beam";
        var kit = new Assembly("viaduct_steel_bay", "viaduct_steel_bay", girder);
        for (int x : new int[]{0, 4}) {
            for (int z : new int[]{-1, 2}) {
                kit.street(x, 0, z, "viaduct_pier_foot", NORTH, "start");
                kit.street(x, 1, z, "viaduct_pier_block", NORTH, "stack");
            }
            for (int z = -1; z <= 2; z++) kit.street(x, 2, z, "viaduct_pier_cap", NORTH, "viaduct_cap");
            kit.street(x, 2, -2, "viaduct_bearing", NORTH, "viaduct_bearing");
            kit.street(x, 2, 3, "viaduct_bearing", NORTH, "viaduct_bearing");
        }
        for (int x = 0; x <= 4; x++) {
            String suffix = x == 2 ? "_splice" : "";
            kit.street(x, 3, -2, girder + suffix, SOUTH, "viaduct_girder");
            kit.street(x, 3, 3, girder + suffix, NORTH, "viaduct_girder");
            kit.street(x, 4, -2, girder + "_upper" + suffix, SOUTH, "viaduct_girder_top");
            kit.street(x, 4, 3, girder + "_upper" + suffix, NORTH, "viaduct_girder_top");
            kit.street(x, 3, -1, "viaduct_cross_beam_seat", NORTH, "viaduct_seat");
            kit.street(x, 3, 2, "viaduct_cross_beam_seat", SOUTH, "viaduct_seat");
            kit.street(x, 3, 0, x == 2 ? "viaduct_diagonal_brace" : "viaduct_cross_beam", x == 2 ? WEST : NORTH,
                    "viaduct_crossbeam");
            kit.street(x, 3, 1, "viaduct_cross_beam", NORTH, "viaduct_crossbeam");
            for (int z = -1; z <= 2; z++) {
                kit.street(x, 4, z, z == -1 || z == 1 ? "viaduct_cable_walkway" : "viaduct_deck_block", NORTH,
                        "viaduct_deck");
            }
            kit.facing(x, 5, 0, "rail_ballast_track", WEST, "tram_track");
            kit.facing(x, 5, 2, "rail_ballast_track", WEST, "tram_track");
            kit.street(x, 5, 3, "viaduct_guard", NORTH, "viaduct_guard");
        }
        return kit.finish(SOUTH);
    }

    private static Example catenary() {
        var kit = new Assembly("rail_overhead_gantry", "rail_overhead_gantry", "viaduct_contact_mast");
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z <= 5; z++) {
                kit.street(x, 0, z, "viaduct_deck_block", NORTH, "join");
            }
            kit.facing(x, 1, 2, "rail_ballast_track", WEST, "tram_track");
            kit.facing(x, 1, 4, "rail_ballast_track", WEST, "tram_track");
        }
        for (int z : new int[]{0, 5}) {
            kit.street(1, 1, z, "viaduct_contact_base", NORTH, "gantry_foot");
            for (int y = 2; y < 5; y++) kit.street(1, y, z, "viaduct_contact_mast", NORTH, "stack");
            kit.street(1, 5, z, "viaduct_contact_head", z == 0 ? NORTH : SOUTH, "gantry_head");
        }
        for (int z = 1; z <= 4; z++) {
            kit.street(1, 5, z, z % 2 == 0 ? "viaduct_contact_dropper" : "viaduct_contact_crossbar", NORTH,
                    z % 2 == 0 ? "gantry_dropper" : "gantry_crossbar");
        }
        for (int z : new int[]{2, 4}) {
            kit.street(1, 4, z, "viaduct_contact_wire_hanger", NORTH, "gantry_hanger");
            for (int x : new int[]{0, 2}) kit.street(x, 4, z, "viaduct_contact_wire", NORTH, "gantry_wire");
        }
        return kit.finish(SOUTH);
    }

    private static Example junction() {
        String mast = "road_signal_mast_segment";
        var kit = new Assembly("junction_signal_assembly", "junction_signal_assembly", mast);
        for (int y = 0; y < 5; y++) kit.street(0, y, 0, mast, NORTH, y == 0 ? "align" : "stack");
        for (int x = 1; x <= 3; x++) kit.street(x, 4, 0, "road_signal_mast_arm", NORTH, "signal_mount_arm");
        kit.street(2, 3, 0, "junction_signal_head_stop", NORTH, "signal_motor");
        kit.street(0, 2, 1, "junction_pedestrian_head_stop", SOUTH, "signal_pedestrian");
        return kit.finish(SOUTH);
    }

    private static Example railCrossing() {
        String light = "rail_crossing_warning_light";
        var kit = new Assembly("rail_level_crossing", "rail_level_crossing", light);
        kit.facing(1, 0, 2, "rail_crossing_pole", WEST, "align");
        kit.facing(1, 1, 2, "rail_crossing_pole_segment", WEST, "stack");
        kit.facing(1, 2, 2, light, WEST, "crossing_light");
        kit.facing(0, 0, 2, "rail_crossing_alarm_box", WEST, "align");
        for (int z = -2; z <= 2; z++) kit.facing(3, 0, z, "rail_crossing_panel", NORTH, "crossing_deck");
        for (int z = -1; z <= 1; z++) {
            for (int x : new int[]{1, 2, 4, 5}) kit.put(x, 0, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState(), "join");
        }
        var barrier = state("rail_crossing_barrier").setValue(FACING, EAST);
        var warning = state(light).setValue(FACING, WEST);
        kit.put(1, 0, -2, barrier, "crossing_arm", FACING);
        kit.put(1, 2, 3, Blocks.REDSTONE_BLOCK.defaultBlockState(), "crossing_power");
        kit.put(1, 0, -3, Blocks.REDSTONE_BLOCK.defaultBlockState(), "crossing_power");
        kit.put(1, 0, -2, barrier.setValue(BlockStateProperties.POWERED, true), "crossing_test", FACING, BlockStateProperties.POWERED);
        kit.put(1, 2, 2, warning.setValue(BlockStateProperties.POWERED, true), "crossing_test", FACING, BlockStateProperties.POWERED);
        return kit.finish(WEST);
    }

    private static Example platformGates() {
        String gate = "station_platform_gate";
        var kit = new Assembly("station_linked_gates", "station_linked_gates", gate);
        for (int x = 0; x < 4; x++) kit.facing(x, 0, 1, "tram_platform_warning_strip", SOUTH, "tram_edge");
        kit.facing(0, 0, 0, gate, NORTH, "gate_two_cells");
        kit.facing(2, 0, 0, gate, NORTH, "gate_two_cells");
        kit.facing(0, 0, -1, "station_waiting_seat", SOUTH, "aisle_clearance");
        kit.facing(1, 0, -1, "station_waiting_seat", SOUTH, "join");
        var lever = Blocks.LEVER.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR)
                .setValue(FACING, NORTH);
        kit.put(3, 0, -1, lever, "gate_power");
        kit.put(3, 0, -1, lever.setValue(BlockStateProperties.POWERED, true), "gate_switch", BlockStateProperties.POWERED);
        var closed = state(gate).setValue(FACING, NORTH);
        var open = ((CityFixtureBlock) closed.getBlock()).withPose(closed, "open");
        var pose = closed.getBlock().getStateDefinition().getProperty("pose");
        kit.put(2, 0, 0, open, "gate_test", FACING, pose);
        kit.put(0, 0, 0, open, "gate_test", FACING, pose);
        return kit.finish(NORTH);
    }

    private static Example poleWires() {
        String pole = "urban_utility_pole_three_wire";
        String wire = "utility_wire_block_3";
        var kit = new Assembly("utility_pole_span", "utility_pole_span", pole);
        kit.street(0, 0, 0, pole, NORTH, "pole_align");
        kit.street(4, 0, 0, pole, NORTH, "pole_align");
        for (int x = 1; x < 4; x++) kit.street(x, 4, 0, wire, NORTH, "pole_wire");
        return kit.finish(NORTH);
    }

    private static Example serviceDrop() {
        String wall = "residential_plaster_block";
        String pole = "urban_utility_pole_delivery";
        var kit = new Assembly("utility_house_service", "utility_house_service", "utility_wire_service_drop");
        for (int y = 0; y <= 2; y++) kit.place(0, y, 0, wall, y == 0 ? "start" : "stack");
        kit.street(2, 0, 0, pole, EAST, "pole_align");
        kit.street(1, 2, 0, "utility_wire_entry", EAST, "pole_entry");
        kit.street(1, 3, 0, "utility_wire_service_drop", EAST, "pole_drop");
        return kit.finish(SOUTH);
    }

    private static Example roadsideDrain() {
        String gutter = "kerb_gutter";
        var kit = new Assembly("roadside_drainage", "roadside_drainage", gutter);
        for (int x = 0; x < 4; x++) {
            kit.place(x, 0, -1, "paving_asphalt", "join");
            kit.facing(x, 0, 1, "paving_kerb", NORTH, "kerb_edge");
            kit.facing(x, 0, 0, x == 1 ? "storm_drain_inlet" : gutter, NORTH,
                    x == 1 ? "kerb_inlet" : "kerb_gutter");
        }
        return kit.finish(NORTH);
    }

    private static Example wBeam() {
        String rail = "street_guardrail_w_beam_steel";
        var kit = new Assembly("roadside_w_beam", "roadside_w_beam", rail);
        for (int x = 0; x < 3; x++) kit.street(x, 0, 0, rail, NORTH, x == 0 ? "align" : "join");
        kit.street(-1, 0, 0, rail + "_terminal", NORTH, "wbeam_end");
        kit.street(3, 0, 0, rail + "_terminal", NORTH, "wbeam_end");
        return kit.finish(NORTH);
    }

    private static Example scaffoldTie() {
        String frame = "site_scaffold_frame";
        var kit = new Assembly("scaffold_wall_fixing", "scaffold_wall_fixing", "site_scaffold_tie_short");
        for (int y = 0; y < 3; y++) {
            kit.place(0, y, 1, "residential_plaster_block", y == 0 ? "start" : "stack");
            kit.street(0, y, -1, frame, NORTH, y == 0 ? "align" : "scaffold_stack");
            kit.street(1, y, -1, frame, NORTH, y == 0 ? "scaffold_join" : "scaffold_stack");
        }
        kit.street(0, 1, 0, "site_scaffold_tie_short", NORTH, "scaffold_anchor");
        kit.street(1, 1, 0, "site_scaffold_walkway_steel", NORTH, "scaffold_deck");
        kit.attach(0, 2, -2, "site_scaffold_brace_rise", NORTH, NORTH, "scaffold_face");
        return kit.finish(NORTH);
    }

    private static Example worksiteScreen() {
        String screen = "construction_mesh_safety";
        var kit = new Assembly("worksite_mesh_enclosure", "worksite_mesh_enclosure", screen);
        kit.facing(0, 0, 0, screen, NORTH, "align");
        kit.facing(2, 0, 0, "construction_mesh_corner", NORTH, "mesh_corner_piece");
        kit.facing(2, 0, 1, screen, EAST, "mesh_corner_piece");
        kit.facing(-2, 0, 0, screen, NORTH, "join");
        kit.facing(-3, 0, 0, "construction_mesh_end_brace", SOUTH, "mesh_brace");
        return kit.finish(NORTH);
    }

    private static Example playground() {
        String sand = "park_sandbox";
        var kit = new Assembly("park_sandbox_play_area", "park_sandbox_play_area", sand);
        kit.place(0, 0, 0, sand, "start");
        kit.place(1, 0, 0, sand, "sand_join");
        kit.place(0, 0, 1, sand, "sand_join");
        kit.place(0, 0, 2, sand, "sand_join");
        kit.facing(2, 0, 2, "park_spring_pony", NORTH, "playground_space");
        kit.facing(-2, 0, 0, "park_picnic_table", NORTH, "playground_space");
        return kit.finish(NORTH);
    }
}
