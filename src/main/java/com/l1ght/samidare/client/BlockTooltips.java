package com.l1ght.samidare.client;

import com.l1ght.samidare.tabletop.Tabletop;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.*;
import com.l1ght.samidare.block.konbini.CoolerBlock;
import com.l1ght.samidare.block.konbini.CounterBlock;
import com.l1ght.samidare.block.konbini.DoorBlock;
import com.l1ght.samidare.block.konbini.ShelfBlock;
import com.l1ght.samidare.block.konbini.WindowBlock;
import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.board.BoardBlock;
import com.l1ght.samidare.board.ClassroomBoardBlock;
import com.l1ght.samidare.board.StandingBoardBlock;
import com.l1ght.samidare.board.StationSignBlock;
import com.l1ght.samidare.board.WritableSignBlock;
import com.l1ght.samidare.screen.ScreenBlock;
import com.l1ght.samidare.screen.BillboardBlock;
import com.l1ght.samidare.urban.StreetKit;
import com.l1ght.samidare.urban.StreetTooltips;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class BlockTooltips {
    private static final Map<Item, List<Component>> CACHE = new IdentityHashMap<>();

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        Item item = event.getItemStack().getItem();
        List<Component> lines = CACHE.computeIfAbsent(item, key -> {
            if (key instanceof BlockItem blockItem) return lines(blockItem.getBlock());
            if (key == com.l1ght.samidare.registry.ShrineContent.COIN.get()) return List.of(shrineTooltip("coin"));
            if (key == com.l1ght.samidare.registry.ShrineContent.INCENSE.get()) return List.of(shrineTooltip("incense_item"));
            return List.of();
        });
        var out = event.getToolTip();
        out.addAll(lines);
        // Role tags are server data. Do not retain them in the description cache across reloads.
        if (!(item instanceof BlockItem bi)) return;
        var state = bi.getBlock().defaultBlockState();
        if (com.l1ght.samidare.court.CourtTool.held(event.getItemStack())) {
            out.add(CourtClient.text("hint", PlacementPreview.keyName()).withStyle(ChatFormatting.AQUA));
            out.add(CourtClient.text("floors").withStyle(ChatFormatting.GRAY));
        }
        boolean hints = com.l1ght.samidare.client.settings.ClientSettings.showHints();
        if (hints && state.getBlock() instanceof com.l1ght.samidare.home.BrothKettle) {
            out.add(Component.translatable("home.samidare.district.stock").withStyle(ChatFormatting.GRAY));
            out.add(Component.translatable("home.samidare.district.servings").withStyle(ChatFormatting.GRAY));
        }
        if (hints && state.getBlock() instanceof com.l1ght.samidare.home.HomeBlock home) {
            var entry = com.l1ght.samidare.home.DistrictCatalog.ALL.get(home.id);
            String hint = entry != null ? districtHint(home.id, entry) : switch(home.id){
                case "drawer_chest","microwave_hutch","unit_bath","folding_futon" -> "alternate";
                case "waste_sorting_unit","moving_carton" -> "label";
                case "door_contact" -> "contact";
                case "serving_tray" -> "tray";
                case "game_console" -> "console";
                case "water_heater","bath_controller" -> "pair";
                case "towel_rail" -> "rail";
                case "robot_vacuum" -> "";
                default -> "style";
            };
            if(!hint.isEmpty())out.add(Component.translatable("home.samidare."+hint).withStyle(ChatFormatting.GRAY));
        }
        boolean support=state.is(Tabletop.SUPPORTS), prop=state.is(Tabletop.PLACEABLES);
        if (!support && !prop) return;
        if (support && !Tabletop.MOUNTS.contains(Tabletop.id(state))) {
            String label = Tabletop.id(state).equals("district_single_range")
                    ? "home.samidare.district.range" : "tooltip.samidare.tabletop.support";
            out.add(Component.translatable(label).withStyle(ChatFormatting.AQUA));
        }
        if (prop) out.add(Component.translatable("tooltip.samidare.tabletop.prop").withStyle(ChatFormatting.GREEN));
        if (hints) appendTableHints(out, state, prop);
        if (event.getFlags().isAdvanced()) {
            if (support) out.add(Component.literal("#"+Tabletop.SUPPORTS.location()).withStyle(ChatFormatting.DARK_GRAY));
            if (prop) out.add(Component.literal("#"+Tabletop.PLACEABLES.location()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static String districtHint(String id, com.l1ght.samidare.home.DistrictCatalog.Entry entry) {
        if (id.equals("district_transom")) return "district.transom";
        if (id.equals(com.l1ght.samidare.home.Escalator.RUN) || id.equals(com.l1ght.samidare.home.Escalator.LANDING))
            return "district.travel";
        return switch (entry.action()) {
            case "fixed" -> "";
            case "fridge" -> "district.fridge";
            case "hooks" -> "district.hooks";
            case "seat" -> "district.seat";
            default -> entry.link().isEmpty() ? "district.switch" : "district.linked";
        };
    }

    private static void appendTableHints(List<Component> out, net.minecraft.world.level.block.state.BlockState state, boolean prop) {
        var id=Tabletop.id(state);
        if (prop && Tabletop.isSmall(id)) out.add(Component.translatable("tooltip.samidare.tabletop.take").withStyle(ChatFormatting.GRAY));
        var family=Tabletop.FAMILIES.get(id);
        if (family!=null) {
            String hint=switch (family.kind()) {
                case "fuzukue" -> "drawer";
                case "lp" -> "shelf";
                case "table_number" -> "number";
                case "calendar", "textbook" -> "pages";
                case "bunko" -> "book";
                default -> !family.furniture() && family.views().size()>1 ? "toggle" : null;
            };
            if (hint!=null) out.add(Component.translatable("tooltip.samidare.tabletop."+hint).withStyle(ChatFormatting.GRAY));
        }
    }

    private static Component shrineTooltip(String key) {
        return Component.translatable("tooltip.samidare.shrine." + key).withStyle(ChatFormatting.GRAY);
    }

    private static List<Component> lines(Block block) {
        var key = BuiltInRegistries.BLOCK.getKey(block);
        if (!key.getNamespace().equals(Samidare.MOD_ID)) return List.of();
        List<Component> out = new ArrayList<>();
        for (String k : keys(block, key.getPath()))
            out.add(Component.translatable("tooltip.samidare." + k).withStyle(ChatFormatting.GRAY));
        return out;
    }

    private static List<String> keys(Block block, String id) {
        if (block instanceof JoineryDoorBlock) return List.of("joinery.use", "joinery." + id);
        if (id.startsWith("shrine_")) {
            for (var fixture : com.l1ght.samidare.registry.ShrineContent.FIXTURES) {
                if (!fixture.id().equals(id)) continue;
                return switch (fixture.kind()) {
                    case WALL -> List.of("shrine.ema_hang", "shrine.ema_read", "shrine.ema_remove");
                    case OFFERING -> List.of("shrine.offering");
                    case FORTUNE -> List.of("shrine.fortune");
                    case BELL -> List.of("shrine.bell");
                    case INCENSE -> List.of("shrine.incense");
                    case LANTERN -> List.of("shrine.lantern");
                    case BASIN -> List.of("shrine.basin");
                    case RACK -> List.of("shrine.rack", "shrine.rack_join");
                    case ROOF -> List.of("shrine.roof", "roof_wall_material");
                    case ROPE -> List.of("shrine.rope");
                    case PERIMETER_WALL, PERIMETER_CORNER -> List.of("shrine.perimeter_stack");
                    case PERIMETER_POST -> List.of("shrine.perimeter_stack", "shrine.perimeter_post_join");
                    default -> List.of();
                };
            }
        }
        var street = StreetKit.blocks().get(id);
        if (street != null) return StreetTooltips.keys(id, street);
        if (block instanceof com.l1ght.samidare.board.DirectionBoardBlock) return List.of("direction_board.mount", "direction_board.edit");
        if (block instanceof OfficeDeskBlock) return List.of("street.office_desk");
        if (block instanceof com.l1ght.samidare.city.CityFixtureBlock fixture)
            return com.l1ght.samidare.city.CityFixtureText.tooltips(fixture.spec());
        if (block instanceof CabConsoleBlock) return List.of("cab_console");
        if (CabSeat.isDriverSeat(id)) return List.of("sit");
        if (block instanceof SeawallFenceBlock) return List.of("seawall", "offset");
        if (block instanceof RampRailBlock) return List.of("ramp", "offset");
        if (block instanceof ParkAccessRailBlock) return List.of("park_access_handrail");
        if (block instanceof com.l1ght.samidare.block.ParkRampBlock) return List.of("park_ramp_segments");
        if (block instanceof ParkShrubPlanterBlock) return List.of("connect_corner");
        if (block instanceof EdgeLineBlock.CurtainWall) return List.of("curtain_wall_stack");
        if (EdgeLineBlock.platformWall(block.defaultBlockState())) return List.of("platform_wall_join");
        if (block instanceof EdgeLineBlock) return List.of("corridor_rail_join");
        if (block instanceof RedRailBlock) return id.equals("rail_red_straight") ? List.of("rail_corner", "offset") : List.of("offset");
        if (block instanceof GuardrailBlock) return List.of("connect_corner", "guardrail_shift");
        if (block instanceof ShiftPanelBlock) return List.of("connect_corner", "offset");
        if (block instanceof RailLineBlock) return List.of("connect", "offset");
        if (block instanceof com.l1ght.samidare.block.MeshTransitionPostBlock) return List.of("mesh_transition");
        if (block instanceof ConnectedPanelBlock && (id.startsWith("ball_net") || id.startsWith("green_mesh")))
            return List.of("mesh_height");
        if (block instanceof ConnectedPanelBlock) return List.of(id.startsWith("traffic_cone") ? "cone" : "connect_corner");
        if (block instanceof MeshPostBlock) return List.of("mesh_post");
        if (block instanceof ParasolBlock) return List.of("parasol", "colour");
        if (block instanceof com.l1ght.samidare.vending.DrinkVendingBlock) return List.of("vending_buy", "colour");
        if (block instanceof ColorMultiBlock) return id.equals("vending_snack_2x2") ? List.of("vending_display_only") : List.of("colour");
        if (block instanceof AeroChairBlock) return List.of("sit", "colour");
        if (block instanceof AeroJellyGlassBlock) return List.of("aero_jelly_join", "colour");
        if (SamidareContent.AURORA_GLASS.contains(id)) return List.of("aero_aurora_join");
        if (id.equals("aero_jelly_glass_brick")) return List.of("connect");
        if (block instanceof AeroBarBlock) return List.of("aero_bar_join", "colour");
        if (block instanceof AeroAquariumBlock) return List.of("aero_aquarium_contents");
        if (id.startsWith("aero_ribbon_arc_")) return List.of("aero_ribbon_arc");
        if (block instanceof GardenPlanterBlock) return List.of("garden_planter");
        if (block instanceof GardenPlantBlock.WallVine) return List.of("wall_vine_growth");
        if (id.equals("garden_tree_pit_open") || id.startsWith("garden_tree_support_")) return List.of("garden_tree_fit");
        if (block instanceof com.l1ght.samidare.block.GardenTreeBlock) return List.of("tree_prune");
        if (block instanceof GroundLitterBlock) return List.of("ground_litter");
        if (id.startsWith("construction_mesh_")) return List.of("mesh_snap");
        if (id.startsWith("torii_") && id.endsWith("_beam")) return List.of("torii_beam");
        if (id.startsWith("torii_") && id.endsWith("_tip")) return List.of("torii_tip");
        if (block instanceof ShelfBlock) return List.of("connect", "goods");
        if (block instanceof CoolerBlock cooler) return cooler.cabinet() ? List.of("connect") : List.of("connect", "open");
        if (block instanceof UsableFurnitureBlock.Corner) return List.of("connect_corner", "sit");
        if (block instanceof UsableFurnitureBlock.Line) return List.of("connect", "sit");
        if (block instanceof UsableFurnitureBlock.Single) return List.of("sit");
        if (block instanceof com.l1ght.samidare.block.BalconyDeckBlock) return List.of("connect_corner", "balcony_flush");
        if (block instanceof com.l1ght.samidare.block.BalconyDeckBlock.Drain) return List.of("balcony_flush");
        if (block instanceof CounterBlock)
            return id.equals("kitchen_base_cabinet") ? List.of("connect_corner", "drawer") : List.of("connect_corner");
        if (block instanceof RoofBlock.Line) return RoofBlock.inheritsWall(id)
                ? List.of("connect", "form", "roof_wall_material") : List.of("connect", "form");
        if (block instanceof RoofBlock) {
            if (id.startsWith("kawara_")) return List.of("kawara_wall", "roof_wall_material");
            return RoofBlock.inheritsWall(id) ? List.of("form", "roof_wall_material") : List.of("form");
        }
        if (block instanceof SchoolGateBlock) return List.of("connect", "open_row");
        if (block instanceof DoorBlock door) return switch (door.kind) {
            case AUTO -> List.of("auto_door");
            case SLIDING -> List.of("open", "hinge");
            case SWING -> List.of("open");
        };
        if (block instanceof ExportedMultiBlock.Lockable) return List.of("open", "lock");
        if (block instanceof ExportedMultiBlock.Lit) return List.of("open", "light");
        if (block instanceof com.l1ght.samidare.block.konbini.ResidentialAutoDoorBlock) return List.of("auto_door");
        if (block instanceof ExportedMultiBlock.Gate && (id.startsWith("ball_net") || id.startsWith("green_mesh")))
            return List.of("open", "mesh_height");
        if (block instanceof ExportedMultiBlock.Gate || block instanceof com.l1ght.samidare.block.konbini.FreezerBlock)
            return List.of("open");
        if (block instanceof WindowBlock || block instanceof DiningTableBlock || block instanceof ConcreteJoinBlock) return List.of("connect_corner");
        if (block instanceof ConnBlock) return List.of("connect");
        if (block instanceof NoticeBoardBlock) return List.of("notice");
        if (block instanceof com.l1ght.samidare.board.MenuNorenBlock) return List.of("edit", "noren");
        if (block instanceof NorenBlock) return List.of("noren");
        if (block instanceof PoweredDecorationBlock || block instanceof LargeTelevisionBlock) return List.of("power");
        if (block instanceof FanBlock fan) return List.of(fan.outdoor ? "fan_shift" : "power");
        if (id.equals("refrigerator")) return List.of("fridge_door", "shift_power");
        if (id.equals("washing_machine")) return List.of("open", "shift_power");
        if (id.equals("fan_floor") || id.equals("fan_wall")) return List.of("power");
        if (id.startsWith("kitchen_sink") || id.equals("bathroom_vanity")) return List.of("basin_fill");
        if (block instanceof UsableFurnitureBlock.Appliance || block instanceof UsableFurnitureBlock.TallAppliance)
            return id.startsWith("toilet") ? List.of("use", "toilet") : List.of("use");
        if (block instanceof BathtubBlock) return List.of("sit", "bath");
        if (block instanceof FurnitureBedBlock) return List.of("sleep");
        if (block instanceof WritableSignBlock sign) {
            var edit = sign.powered ? "sign_lit" : "edit";
            return id.startsWith("nameplate_") ? List.of(edit, "street.nameplate_mount") : List.of(edit);
        }
        if (block instanceof BoardBlock) return List.of("edit", "board_merge");
        if (block instanceof StandingBoardBlock || block instanceof ClassroomBoardBlock || block instanceof StationSignBlock) return List.of("edit");
        if (block instanceof BillboardBlock) return List.of("billboard_wall", "screen");
        if (block instanceof ScreenBlock) return List.of("screen");
        if (block instanceof com.l1ght.samidare.block.CrossingBlock) return List.of("crossing_power", "barrier_visual");
        if (block instanceof com.l1ght.samidare.block.ParkingGateBlock) return List.of("parking_control", "barrier_visual");
        if (block instanceof com.l1ght.samidare.block.SignalButtonBlock) {
            return List.of(id.equals("road_signal_controller") ? "signal_controller" : "signal_button");
        }
        if (block instanceof com.l1ght.samidare.block.RoadSignalBlock) return List.of("signal_wired");
        if (id.startsWith("downpipe_horizontal")) return List.of("pipe_ports");
        if (id.equals("konbini_fascia_corner")) return List.of("fascia_corner");
        if (id.equals("konbini_facade_trim")) return List.of("fascia_trim");
        if (block instanceof com.l1ght.samidare.block.MountedFittingBlock)
            return id.equals("bus_shelter_bench") ? List.of("shelter_mount", "sit") : List.of("shelter_mount");
        if (block instanceof ManholeBlock) return List.of("manhole");
        return List.of();
    }

    private BlockTooltips() {}
}
