package com.l1ght.samidare.client;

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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class BlockTooltips {
    private static final Map<Item, List<Component>> CACHE = new IdentityHashMap<>();

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        if (!(event.getItemStack().getItem() instanceof BlockItem item)) return;
        List<Component> lines = CACHE.computeIfAbsent(item, key -> lines(item.getBlock()));
        event.getToolTip().addAll(lines);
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
        if (block instanceof CabConsoleBlock) return List.of("cab_console");
        if (CabSeat.isDriverSeat(id)) return List.of("sit");
        if (block instanceof SeawallFenceBlock) return List.of("seawall", "offset");
        if (block instanceof RampRailBlock) return List.of("ramp", "offset");
        if (block instanceof RedRailBlock) return id.equals("rail_red_straight") ? List.of("rail_corner", "offset") : List.of("offset");
        if (block instanceof GuardrailBlock) return List.of("connect_corner", "guardrail_shift");
        if (block instanceof ShiftPanelBlock) return List.of("connect_corner", "offset");
        if (block instanceof RailLineBlock) return List.of("connect", "offset");
        if (block instanceof ConnectedPanelBlock && (id.startsWith("ball_net") || id.startsWith("green_mesh")))
            return List.of("mesh_height");
        if (block instanceof ConnectedPanelBlock) return List.of(id.startsWith("traffic_cone") ? "cone" : "connect_corner");
        if (block instanceof MeshPostBlock) return List.of("mesh_post");
        if (block instanceof ParasolBlock) return List.of("parasol", "colour");
        if (block instanceof ColorMultiBlock) return List.of("colour");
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
        if (block instanceof RoofBlock.Line) return List.of("connect", "form");
        if (block instanceof RoofBlock) return List.of(id.startsWith("kawara_") ? "kawara_wall" : "form");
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
        if (block instanceof WritableSignBlock sign) return sign.powered ? List.of("sign_lit") : List.of("edit");
        if (block instanceof BoardBlock) return List.of("edit", "board_merge");
        if (block instanceof StandingBoardBlock || block instanceof ClassroomBoardBlock || block instanceof StationSignBlock) return List.of("edit");
        if (block instanceof BillboardBlock) return List.of("billboard_wall", "screen");
        if (block instanceof ScreenBlock) return List.of("screen");
        if (block instanceof com.l1ght.samidare.block.CrossingBlock) return List.of("crossing_power");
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
