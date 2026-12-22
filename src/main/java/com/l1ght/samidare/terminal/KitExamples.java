package com.l1ght.samidare.terminal;

import static com.l1ght.samidare.block.FacingBlock.FACING;
import static com.l1ght.samidare.terminal.BuildExamples.item;
import static com.l1ght.samidare.terminal.BuildExamples.state;
import static com.l1ght.samidare.terminal.BuildExamples.step;
import static net.minecraft.core.Direction.NORTH;
import static net.minecraft.core.Direction.SOUTH;

import com.l1ght.samidare.block.GardenTreeBlock;
import com.l1ght.samidare.block.MeshTransitionPostBlock;
import com.l1ght.samidare.registry.GardenTrees;
import com.l1ght.samidare.registry.ShrineContent;
import com.l1ght.samidare.shrine.ShrineRoofBlock;
import com.l1ght.samidare.terminal.BuildExamples.Cell;
import com.l1ght.samidare.terminal.BuildExamples.Example;
import com.l1ght.samidare.terminal.BuildExamples.Step;
import com.l1ght.samidare.urban.StreetBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;

/** Assemblies built from the same pieces and attachments players use out in the world. */
final class KitExamples {
    private KitExamples() {}

    static void addTo(List<Example> examples) {
        for (String color : List.of("red", "white")) examples.add(fuel(color));
        examples.add(bridgeAccess());
        examples.add(bridgeSpan());
        examples.add(carpFlags());
        for (String color : List.of("", "_blue", "_green")) examples.add(scaffold(color));
        for (String color : List.of("black", "red", "navy", "five_color")) examples.add(hangingCarp(color));
        examples.add(ema());
        examples.add(shrine());
        examples.add(shrineApproach());
        for (var tree : GardenTrees.ALL) {
            for (String fitting : List.of("pit_open", "support_double_stake", "support_bamboo")) {
                examples.add(tree(tree.id(), fitting));
            }
        }
        examples.add(office());
        examples.add(busShelter());
        examples.add(tramStop());
        examples.add(fence("green_mesh_fence", "green_mesh_gate", "green_mesh_end_post"));
        examples.add(fence("green_mesh_tall", "green_mesh_tall_gate", "green_mesh_tall_end_post"));
        examples.add(fence("ball_net", "ball_net_gate", "ball_net_end_post"));
        examples.add(meshTransition("green_mesh_fence", MeshTransitionPostBlock.GREEN, "green_mesh_tall"));
        examples.add(meshTransition("ball_net_single", MeshTransitionPostBlock.BALL, "ball_net"));
        examples.add(shopFront());
        examples.add(streetLight());
    }

    private static Example fuel(String color) {
        String island = "fuel_station_island_island";
        String roof = "fuel_station_canopy_" + color;
        var kit = new Assembly("fuel_stop_" + color, "fuel_stop", roof);
        kit.street(0, 0, 0, "fuel_island_canopy_column_base", NORTH, "fuel_column");
        kit.street(4, 0, 0, "fuel_island_canopy_column_base", NORTH, "fuel_column");
        for (int x : new int[]{-1, 1, 3, 5}) kit.street(x, 0, 0, island, NORTH, "fuel_island");
        kit.street(2, 0, 0, "fuel_dispenser_island", NORTH, "fuel_pump");
        // Canopy placement fixes the internal rotation, with joints selecting the visible edges.
        for (int x : new int[]{0, -1, 1, 2, 3, 4, 5}) {
            for (int z : new int[]{0, -1, 1}) kit.place(x, 4, z, roof, x == 0 && z == 0 ? "fuel_roof" : "fuel_roof_join");
        }
        kit.street(2, 3, 1, "fuel_canopy_light_block", NORTH, "fuel_light");
        kit.street(1, 4, -2, "fuel_station_brand_sign_block", NORTH, "fuel_sign");
        return kit.finish(NORTH);
    }

    private static Example bridgeAccess() {
        String stair = "footbridge_stair_lower", landing = "footbridge_landing_half";
        var kit = new Assembly("footbridge_access", "footbridge_access", stair);
        for (int z = 0; z < 4; z++) {
            for (int x = 0; x < 2; x++) {
                kit.form(x, z / 2, z, stair, z % 2 == 0 ? "join_0" : "high_join_0", SOUTH,
                        z == 0 ? (x == 0 ? "bridge_start" : "bridge_widen") : "bridge_next");
            }
        }
        for (int x = 0; x < 2; x++) kit.form(x, 1, 4, landing, "level_edge_0", SOUTH, "bridge_landing");
        for (int x = 0; x < 2; x++) kit.street(x, 1, 5, "footbridge_walk_deck", SOUTH, "bridge_deck");
        kit.street(0, 2, 5, "footbridge_edge_corner", Direction.WEST, "walk_edge");
        kit.street(1, 2, 5, "footbridge_edge_corner", Direction.EAST, "walk_edge");
        return kit.finish(NORTH);
    }

    private static Example bridgeSpan() {
        String deck = "footbridge_walk_deck";
        var kit = new Assembly("footbridge_span", "footbridge_span", deck);
        kit.street(0, 0, 0, "footbridge_support_foot", NORTH, "start");
        kit.street(0, 1, 0, "footbridge_support_column", NORTH, "stack");
        kit.street(0, 2, 0, "footbridge_support_cap", NORTH, "stack");
        kit.street(0, 3, 0, "footbridge_bearing_cap", NORTH, "bridge_bearing");
        for (int z : new int[]{-1, 1}) kit.street(0, 3, z, "footbridge_underbeam", NORTH, "bridge_beam");
        for (int z = -1; z <= 1; z++) kit.street(0, 4, z, deck, NORTH, "bridge_deck");
        for (int z : new int[]{-1, 1}) {
            kit.street(1, 3, z, "footbridge_underbeam", NORTH, "bridge_beam");
            kit.street(1, 4, z, deck, NORTH, "bridge_deck");
        }
        kit.street(1, 4, 0, deck, NORTH, "bridge_deck");
        kit.street(1, 3, 0, "footbridge_service_light_block", NORTH, "ceiling");
        for (int x = 0; x <= 1; x++) {
            kit.street(x, 5, -1, "footbridge_edge_panel", NORTH, "walk_edge");
            kit.street(x, 5, 1, "footbridge_edge_panel", SOUTH, "walk_edge");
        }
        return kit.finish(NORTH);
    }

    private static Example carpFlags() {
        String mast = "koinobori_mast";
        var kit = new Assembly("carp_mast", "carp_mast", mast);
        carpPole(kit, 4);
        kit.attach(1, 0, 0, "koinobori_navy", NORTH, Direction.EAST, "carp_side");
        kit.attach(1, 1, 0, "koinobori_red", NORTH, Direction.EAST, "carp_side");
        kit.attach(1, 2, 0, "koinobori_black", NORTH, Direction.EAST, "carp_side");
        kit.attach(1, 3, 0, "koinobori_five_color", NORTH, Direction.EAST, "carp_side");
        return kit.finish(NORTH);
    }

    private static Example hangingCarp(String color) {
        String flag = "koinobori_" + color + "_hanging";
        var kit = new Assembly("carp_mast_hanging_" + color, "carp_hanging", flag);
        carpPole(kit, 5);
        kit.attach(1, 4, 0, flag, NORTH, Direction.EAST, "carp_hanging");
        return kit.finish(NORTH);
    }

    private static void carpPole(Assembly kit, int height) {
        for (int y = 0; y < height; y++) kit.street(0, y, 0, "koinobori_mast", NORTH, y == 0 ? "align" : "stack");
        // The spinner is rotationally symmetric at its mount and does not need a specific facing.
        kit.steps.add(step(new BlockPos(0, height, 0), "koinobori_pinwheel", "carp_wheel").clickFrom(Direction.UP));
    }

    private static Example scaffold(String color) {
        String frame = "site_scaffold_frame" + color;
        var kit = new Assembly("scaffold_bay" + color, "scaffold_bay", frame);
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) kit.street(x, y, 0, frame, SOUTH,
                    y == 0 ? (x == 0 ? "align" : "scaffold_join") : "scaffold_stack");
        }
        kit.street(0, 1, -1, "scaffold_walk_plank_end", SOUTH, "scaffold_deck");
        kit.street(1, 1, -1, color.equals("_green") ? "site_scaffold_walkway_wood" : "site_scaffold_walkway_steel", SOUTH, "scaffold_deck");
        kit.street(2, 1, -1, "scaffold_walk_plank_hatch_open", SOUTH, "scaffold_hatch");
        kit.street(2, 0, -1, "scaffold_ladder_lower", NORTH, "scaffold_ladder");
        kit.street(2, 2, -1, "scaffold_ladder_upper", NORTH, "scaffold_ladder");
        kit.attach(0, 0, 1, "site_scaffold_brace_cross", SOUTH, SOUTH, "scaffold_face");
        String screen = switch (color) {
            case "_green" -> "site_scaffold_screen_olive";
            case "_blue" -> "site_scaffold_screen_woven";
            default -> "site_scaffold_screen_gray";
        };
        for (int x = 0; x < 3; x++) kit.attach(x, 2, 1, screen, SOUTH, SOUTH, "scaffold_face");
        return kit.finish(SOUTH);
    }

    private static Example ema() {
        String wall = ShrineContent.EMA_WALL;
        var kit = new Assembly("ema_wall", "ema_wall", wall);
        kit.facing(0, 0, 0, wall, NORTH, "ema_wall");
        kit.steps.add(new Step(new BlockPos(-1, 0, 0), ShrineContent.EMA.get(), "ema_hang",
                List.of(new Cell(BlockPos.ZERO, state(wall).setValue(FACING, NORTH))), List.of(FACING), false,
                BuildExamples.HungEma.INSTANCE));
        return kit.finish(NORTH);
    }

    private static Example shrine() {
        var kit = new Assembly("shrine_hall", "shrine_hall", "shrine_roof_ridge");
        for (int z = -1; z <= 4; z++) {
            for (int x = -1; x <= 1; x++) kit.place(x, 0, z, "shrine_veranda_planks", "shrine_floor");
        }
        for (int x : new int[]{-1, 1}) {
            kit.facing(x, 1, 0, "shrine_pillar_plinth", NORTH, "shrine_pier");
            kit.facing(x, 2, 0, "shrine_beam_bracket", NORTH, "shrine_bracket");
            for (int z = 1; z <= 4; z++) {
                Direction front = x < 0 ? Direction.WEST : Direction.EAST;
                kit.facing(x, 1, z, "shrine_board_wall", front, "align");
                kit.facing(x, 2, z, "shrine_lattice_panel", front, "stack");
                if (z < 4) kit.place(x, 3, z, "shrine_plaster_wall", "stack");
            }
        }
        kit.facing(0, 1, 4, "shrine_board_wall", SOUTH, "align");
        kit.place(0, 2, 4, "shrine_plaster_wall", "stack");
        kit.facing(0, 2, 0, "shrine_prayer_bell", NORTH, "shrine_bell");
        kit.facing(0, 1, -1, "shrine_offertory_box", NORTH, "shrine_offering");
        for (int x = -1; x <= 1; x++) {
            kit.facing(x, 3, 0, "shrine_roof_eave", NORTH, "shrine_eave");
            kit.facing(x, 3, 4, "shrine_roof_eave", SOUTH, "shrine_eave");
            for (int z : new int[]{1, 3}) {
                Direction front = z == 1 ? NORTH : SOUTH;
                String slope = "shrine_roof_slope";
                kit.facing(x, 4, z, slope, front, "shrine_slope");
                if (x != 0) kit.steps.add(step(new BlockPos(x, 4, z), state(slope).setValue(FACING, front)
                        .setValue(ShrineRoofBlock.FULL_WALL, true), item(slope), "shrine_infill", FACING, ShrineRoofBlock.FULL_WALL));
            }
            kit.facing(x, 5, 2, x == 0 ? "shrine_roof_katsuogi" : "shrine_roof_chigi",
                    x == 1 ? SOUTH : NORTH, "shrine_ridge");
        }
        return kit.finish(NORTH);
    }

    private static Example shrineApproach() {
        var kit = new Assembly("shrine_approach", "shrine_approach", "shrine_stone_threshold");
        for (int x = -1; x <= 1; x++) kit.facing(x, 0, 0, "shrine_stone_threshold", NORTH, "join");
        kit.facing(-2, 0, 0, "shrine_komainu_a", NORTH, "align");
        kit.facing(2, 0, 0, "shrine_komainu_un", NORTH, "align");
        kit.facing(-2, 0, 1, "shrine_chozu_basin", NORTH, "shrine_water");
        kit.facing(-2, 0, 2, "shrine_incense_burner", NORTH, "shrine_incense");
        kit.facing(2, 0, 1, "shrine_omikuji_box", NORTH, "shrine_fortune");
        kit.facing(2, 0, 2, "shrine_omikuji_rack", NORTH, "shrine_tie");
        kit.facing(3, 0, 2, "shrine_omikuji_rack", NORTH, "join");
        return kit.finish(NORTH);
    }

    private static Example tree(String id, String kind) {
        String fitting = "garden_tree_" + kind;
        var kit = new Assembly(id + "_" + kind, "tree." + kind, id);
        var planted = state(id).setValue(FACING, NORTH);
        kit.steps.add(step(BlockPos.ZERO, planted, item(id), "tree_space", FACING));
        var base = Objects.requireNonNull(((GardenTreeBlock) planted.getBlock()).withFitting(planted, state(fitting).getBlock()));
        kit.steps.add(new Step(BlockPos.ZERO, item(fitting), "tree_fit", List.of(new Cell(BlockPos.ZERO, base)),
                List.of(FACING, Objects.requireNonNull(planted.getBlock().getStateDefinition().getProperty("part"))), false));
        return kit.finish(NORTH);
    }

    private static Example office() {
        var kit = new Assembly("office_terminal", "office_terminal", "office_desk");
        for (int x = -1; x <= 1; x++) kit.facing(x, 0, 0, "office_desk", NORTH, x == -1 ? "align" : "join");
        kit.facing(0, 1, 0, "build_laptop", NORTH, "desk_laptop");
        kit.facing(-1, 1, 0, "television", NORTH, "desk_tv");
        kit.facing(1, 1, 0, "fan_desk", NORTH, "desk_fan");
        return kit.finish(NORTH);
    }

    private static Example busShelter() {
        var kit = new Assembly("bus_boarding", "bus_boarding", "bus_stop_platform");
        for (int x = 0; x <= 3; x++) kit.facing(x, 0, 0, "bus_stop_platform", NORTH, "join");
        kit.facing(0, 0, 1, "bus_shelter_right", NORTH, "align");
        kit.facing(1, 0, 1, "bus_shelter_bay", NORTH, "join");
        kit.facing(2, 0, 1, "bus_shelter_bay", NORTH, "join");
        kit.facing(3, 0, 1, "bus_shelter_left", NORTH, "join");
        kit.facing(4, 0, 1, "bus_stop_sign", NORTH, "stop_sign");
        return kit.finish(NORTH);
    }

    private static Example tramStop() {
        var kit = new Assembly("tram_warning_edge", "tram_warning_edge", "tram_platform_warning_strip");
        for (int x = 0; x < 4; x++) {
            kit.facing(x, 0, 0, "tram_platform_warning_strip", NORTH, "tram_edge");
            kit.facing(x, 0, -1, "rail_ballast_track", Direction.WEST, "tram_track");
        }
        return kit.finish(NORTH);
    }

    private static Example fence(String panel, String gate, String post) {
        var kit = new Assembly(panel + "_entrance", "mesh_entry", panel);
        kit.facing(0, 0, 0, gate, NORTH, "align");
        for (int x : new int[]{-1, -2, 1}) kit.place(x, 0, 0, panel, "mesh_join");
        kit.place(1, 0, 1, panel, "turn");
        kit.place(-3, 0, 0, post, "mesh_end");
        var open = state(gate).setValue(FACING, NORTH).setValue(BlockStateProperties.OPEN, true);
        kit.steps.add(step(BlockPos.ZERO, open, item(gate), "mesh_open", FACING, BlockStateProperties.OPEN));
        return kit.finish(NORTH);
    }

    private static Example meshTransition(String low, String post, String high) {
        var kit = new Assembly(post, "mesh_transition", post);
        kit.place(0, 0, 0, low, "start");
        kit.place(-1, 0, 0, low, "join");
        kit.steps.add(step(new BlockPos(1, 0, 0), post, "mesh_transition").clickFrom(Direction.EAST));
        kit.place(2, 0, 0, high, "mesh_transition_high");
        kit.place(3, 0, 0, high, "join");
        return kit.finish(NORTH);
    }

    private static Example shopFront() {
        String sign = "commercial_shop_header_tile_diner";
        var kit = new Assembly("diner_frontage", "diner_frontage", sign);
        for (int y = 0; y <= 2; y++) {
            for (int x = 0; x < 3; x++) kit.place(x, y, 1, "fuel_mart_tile_block", "join");
        }
        kit.street(2, 1, 0, "urban_retail_awning_red_end_left", NORTH, "wall_front");
        kit.street(1, 1, 0, "urban_retail_awning_red_middle", NORTH, "wall_front");
        kit.street(0, 1, 0, "urban_retail_awning_red_end_right", NORTH, "wall_front");
        for (int x = 0; x < 3; x++) kit.street(x, 2, 0, sign, NORTH, "wall_header");
        return kit.finish(NORTH);
    }

    private static Example streetLight() {
        var kit = new Assembly("street_light_stack", "street_light_stack", "street_light_head");
        kit.facing(0, 0, 0, "street_light_base", NORTH, "start");
        for (int y = 1; y <= 2; y++) kit.facing(0, y, 0, "street_light_pole", NORTH, "stack");
        kit.facing(0, 3, 0, "street_light_head", NORTH, "lamp_head");
        return kit.finish(NORTH);
    }

    static final class Assembly {
        final String id, title, subject;
        final List<Step> steps = new ArrayList<>();

        Assembly(String id, String title, String subject) {
            this.id = id;
            this.title = title;
            this.subject = subject;
        }

        void place(int x, int y, int z, String id, String hint) { steps.add(step(new BlockPos(x, y, z), id, hint)); }

        void put(int x, int y, int z, BlockState state, String hint, Property<?>... required) {
            steps.add(step(new BlockPos(x, y, z), state, state.getBlock().asItem(), hint, required));
        }

        void facing(int x, int y, int z, String id, Direction facing, String hint) {
            var placed = state(id).trySetValue(FACING, facing);
            if (placed.hasProperty(FACING)) put(x, y, z, placed, hint, FACING);
            else put(x, y, z, placed, hint);
        }

        void street(int x, int y, int z, String id, Direction facing, String hint) { form(x, y, z, id, null, facing, hint); }

        void attach(int x, int y, int z, String id, Direction facing, Direction face, String hint) {
            var block = (StreetBlock) state(id).getBlock();
            steps.add(step(new BlockPos(x, y, z), block.state(null, facing), item(id), hint, FACING).clickFrom(face));
        }

        void form(int x, int y, int z, String id, String name, Direction facing, String hint) {
            var block = (StreetBlock) state(id).getBlock();
            steps.add(step(new BlockPos(x, y, z), block.state(name, facing), item(id), hint, FACING));
        }

        Example finish(Direction front) { return new Example(id, title, item(subject).getDefaultInstance().getHoverName(), List.copyOf(steps), front); }
    }
}
