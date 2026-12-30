package com.l1ght.samidare.registry;

import com.l1ght.samidare.platform.Entries;
import com.l1ght.samidare.platform.Entries.Ref;
import com.l1ght.samidare.block.Trueno;
import com.l1ght.samidare.block.Bicycle;
import com.l1ght.samidare.block.Motorcycle;
import com.l1ght.samidare.block.BicycleRack;
import com.l1ght.samidare.tabletop.Tabletop;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.AeroAquariumBlock;
import com.l1ght.samidare.block.AeroBarBlock;
import com.l1ght.samidare.block.AeroChairBlock;
import com.l1ght.samidare.block.AeroJellyGlassBlock;
import com.l1ght.samidare.block.AuroraPaneBlock;
import com.l1ght.samidare.block.ColorMultiBlock;
import com.l1ght.samidare.vending.Drink;
import com.l1ght.samidare.vending.DrinkVendingBlock;
import com.l1ght.samidare.block.ApplianceBlocks;
import com.l1ght.samidare.block.BathtubBlock;
import com.l1ght.samidare.block.BusShelterBlock;
import com.l1ght.samidare.block.ResizedSignBlock;
import com.l1ght.samidare.block.LargeTelevisionBlock;
import com.l1ght.samidare.block.DiningTableBlock;
import com.l1ght.samidare.block.FurnitureBedBlock;
import com.l1ght.samidare.block.FurnitureSeat;
import com.l1ght.samidare.home.RollerCargo;
import com.l1ght.samidare.block.MeshPostBlock;
import com.l1ght.samidare.block.UsableFurnitureBlock;
import com.l1ght.samidare.board.StationSignBlock;
import com.l1ght.samidare.block.ConnectedPanelBlock;
import com.l1ght.samidare.block.ConnBlock;
import com.l1ght.samidare.block.ExportedMultiBlock;
import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.GardenPlanterBlock;
import com.l1ght.samidare.block.GardenTreeBlock;
import com.l1ght.samidare.block.GroundLitterBlock;
import com.l1ght.samidare.block.GuardrailBlock;
import com.l1ght.samidare.block.HousingGateBlock;
import com.l1ght.samidare.block.LiddedBinBlock;
import com.l1ght.samidare.block.OpenBinBlock;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.block.ManholeBlock;
import com.l1ght.samidare.block.MultiBlockItem;
import com.l1ght.samidare.board.DirectionBoardBlock;
import com.l1ght.samidare.block.NoticeBoardBlock;
import com.l1ght.samidare.block.ParkAssemblyBlock;
import com.l1ght.samidare.block.PlanarMultiBlock;
import com.l1ght.samidare.block.PoweredDecorationBlock;
import com.l1ght.samidare.block.SchoolGateBlock;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.block.RampRailBlock;
import com.l1ght.samidare.block.RedRailBlock;
import com.l1ght.samidare.block.StreetLampBlock;
import com.l1ght.samidare.block.StreetLampLightBlock;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.block.floor.FloorColumnBlock;
import com.l1ght.samidare.block.floor.FloorPlateBlock;
import com.l1ght.samidare.block.floor.FloorShapeBlock;
import com.l1ght.samidare.block.konbini.CoolerBlock;
import com.l1ght.samidare.block.konbini.AutoDoorBlock;
import com.l1ght.samidare.block.konbini.AutoDoorBlockEntity;
import com.l1ght.samidare.block.konbini.CounterBlock;
import com.l1ght.samidare.block.konbini.CountertopApplianceBlock;
import com.l1ght.samidare.block.konbini.DoorBlock;
import com.l1ght.samidare.block.konbini.ShelfBlock;
import com.l1ght.samidare.block.konbini.WindowBlock;
import com.l1ght.samidare.board.Board;
import com.l1ght.samidare.board.BoardBlock;
import com.l1ght.samidare.board.BoardBlockEntity;
import com.l1ght.samidare.board.ClassroomBoardBlock;
import com.l1ght.samidare.board.StandingBoardBlock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;

public final class SamidareContent {
    public static final List<String> AERO_RIBBON_TILES = List.of("aero_ribbon_straight", "aero_ribbon_end",
            "aero_ribbon_arc_00", "aero_ribbon_arc_01", "aero_ribbon_arc_10", "aero_ribbon_arc_11");
    public static final List<String> AURORA_GLASS = List.of("aero_aurora_glass", "aero_aurora_glass_blue_lavender");

    private static final Entries<net.minecraft.world.entity.EntityType<?>> ENTITIES =
            new Entries<>(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE);
    public static final Ref<net.minecraft.world.entity.EntityType<RollerCargo>> ROLLER_CARGO =
            ENTITIES.register("roller_cargo", () -> net.minecraft.world.entity.EntityType.Builder
                    .<RollerCargo>of(RollerCargo::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(.34f, .3f).fireImmune().noSummon().clientTrackingRange(4).updateInterval(2).build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, net.minecraft.resources.Identifier.parse("samidare:roller_cargo"))));
    public static final Ref<net.minecraft.world.entity.EntityType<FurnitureSeat>> FURNITURE_SEAT =
            ENTITIES.register("furniture_seat", () -> net.minecraft.world.entity.EntityType.Builder
                    .<FurnitureSeat>of(FurnitureSeat::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(.1f, .1f).noSave().noSummon().clientTrackingRange(4).build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, net.minecraft.resources.Identifier.parse("samidare:furniture_seat"))));
    public static final net.minecraft.resources.Identifier SHELF_GOODS =
            net.minecraft.resources.Identifier.fromNamespaceAndPath(Samidare.MOD_ID, "shelf_goods");
    public static final Entries<Block> BLOCKS = new Entries<>(net.minecraft.core.registries.BuiltInRegistries.BLOCK);
    public static final Ref<BicycleRack.Bay> BICYCLE_BAY = BLOCKS.register("bicycle_bay",
            () -> new BicycleRack.Bay(decoration().dynamicShape().noLootTable()));
    public static final Entries<Item> ITEMS = new Entries<>(net.minecraft.core.registries.BuiltInRegistries.ITEM);
    public static final Entries<CreativeModeTab> TABS = new Entries<>(net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB);
    public static final Entries<BlockEntityType<?>> BLOCK_ENTITY_TYPES = new Entries<>(net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE);
    public static final Ref<BlockEntityType<com.l1ght.samidare.home.HomeMemory>> HOME_BE =
            BLOCK_ENTITY_TYPES.register("home_control", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(com.l1ght.samidare.home.HomeMemory::new,
                    com.l1ght.samidare.home.HomeCatalog.memoryBlocks()).build());
    public static final Ref<BlockEntityType<GroundLitterBlock.Entity>> GROUND_LITTER_BE =
            BLOCK_ENTITY_TYPES.register("ground_litter", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(GroundLitterBlock.Entity::new,
                    java.util.Arrays.stream(GroundLitterBlock.Material.values())
                            .map(material -> SamidareContent.BLOCKS_BY_ID.get(material.id()).get())
                            .toArray(Block[]::new)).build());
    public static final Ref<BlockEntityType<com.l1ght.samidare.block.FanBlock.RotorEntity>> FAN_BE =
            BLOCK_ENTITY_TYPES.register("fan_rotor", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(com.l1ght.samidare.block.FanBlock.RotorEntity::new,
                    SamidareContent.BLOCKS_BY_ID.get("fan_desk").get(), SamidareContent.BLOCKS_BY_ID.get("air_conditioner_outdoor").get(),
                    SamidareContent.BLOCKS_BY_ID.get("fan_floor").get(), SamidareContent.BLOCKS_BY_ID.get("fan_wall").get(),
                    SamidareContent.BLOCKS_BY_ID.get("washing_machine").get()).build());
    public static final Ref<BlockEntityType<com.l1ght.samidare.block.CrossingBlock.Entity>> CROSSING_BE =
            BLOCK_ENTITY_TYPES.register("rail_crossing", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(com.l1ght.samidare.block.CrossingBlock.Entity::new,
                    SamidareContent.BLOCKS_BY_ID.get("rail_crossing_barrier").get(), SamidareContent.BLOCKS_BY_ID.get("rail_crossing_warning_light").get(),
                    SamidareContent.BLOCKS_BY_ID.get("rail_crossing_warning_light_mount").get()).build());
    public static final Ref<BlockEntityType<com.l1ght.samidare.block.RoadSignalBlock.Entity>> ROAD_SIGNAL_BE =
            BLOCK_ENTITY_TYPES.register("road_signal", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(com.l1ght.samidare.block.RoadSignalBlock.Entity::new,
                    SamidareContent.BLOCKS_BY_ID.get("road_signal_vehicle").get(), SamidareContent.BLOCKS_BY_ID.get("road_signal_pedestrian").get()).build());
    public static final Ref<BlockEntityType<com.l1ght.samidare.block.ParkingGateBlock.Entity>> PARKING_GATE_BE =
            BLOCK_ENTITY_TYPES.register("parking_gate", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(com.l1ght.samidare.block.ParkingGateBlock.Entity::new,
                    SamidareContent.BLOCKS_BY_ID.get("parking_barrier_gate").get()).build());
    public static final Ref<BlockEntityType<com.l1ght.samidare.block.ShowerBlock.Entity>> SHOWER_BE =
            BLOCK_ENTITY_TYPES.register("shower", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(com.l1ght.samidare.block.ShowerBlock.Entity::new,
                    SamidareContent.BLOCKS_BY_ID.get("shower_fixture").get()).build());
    public static final Ref<StreetLampLightBlock> STREET_LAMP_LIGHT = BLOCKS.register("street_lamp_light",
            () -> new StreetLampLightBlock(com.l1ght.samidare.platform.Entries.block().noCollision().noOcclusion().replaceable().noLootTable()
                    .lightLevel(state -> 15).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    public static final Map<String, Ref<? extends Block>> BLOCKS_BY_ID = new LinkedHashMap<>();
    public static final Map<String, Ref<? extends Item>> ITEMS_BY_ID = new LinkedHashMap<>();
    public static final Map<String, List<Ref<? extends Item>>> TAB_ITEMS = new LinkedHashMap<>();
    public static final Ref<BlockEntityType<com.l1ght.samidare.city.CityFixtureEntity>> CITY_FIXTURE_BE =
            BLOCK_ENTITY_TYPES.register("city_fixture", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(com.l1ght.samidare.city.CityFixtureEntity::new,
                    com.l1ght.samidare.city.CityFixtures.ALL.stream().filter(com.l1ght.samidare.city.CityFixtures.Spec::needsEntity)
                            .map(spec -> BLOCKS_BY_ID.get(spec.id()).get()).toArray(Block[]::new)).build());
    public static final List<Ref<? extends Block>> TRAM_DOORS = new ArrayList<>();
    public static final Ref<AutoDoorBlock> AUTO_DOOR = BLOCKS.register("konbini_auto_door",
            () -> new AutoDoorBlock(decoration()));
    public static final Ref<BlockEntityType<AutoDoorBlockEntity>> AUTO_DOOR_BE =
            BLOCK_ENTITY_TYPES.register("auto_door", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(AutoDoorBlockEntity::new,
                    AUTO_DOOR.get(), BLOCKS_BY_ID.get("door_sliding_automatic").get()).build());

    public static final Ref<Block> BOARD_SIGN = BLOCKS.register("shop_signboard", () -> new BoardBlock(
            decoration().lightLevel(state -> state.getValue(BoardBlock.GLOWING) ? 8 : 0), Board.Kind.SIGN));
    public static final Ref<Block> BOARD_BLACK = BLOCKS.register("blackboard_wall_panel", () -> new BoardBlock(wood().noOcclusion(), Board.Kind.BLACK));
    public static final Ref<Block> BOARD_WHITE = BLOCKS.register("whiteboard_wall_panel", () -> new BoardBlock(decoration(), Board.Kind.WHITE));
    public static final Ref<Block> STANDING_BLACK = BLOCKS.register("blackboard_standing", () -> new StandingBoardBlock(wood().noOcclusion(), Board.Kind.BLACK));
    public static final Ref<Block> STANDING_WHITE = BLOCKS.register("whiteboard_standing", () -> new StandingBoardBlock(decoration(), Board.Kind.WHITE));
    private static final Ref<ClassroomBoardBlock> CLASSROOM_BOARD = BLOCKS.register("classroom_blackboard",
            () -> new ClassroomBoardBlock(wood().noOcclusion(), false));
    private static final Ref<ClassroomBoardBlock> CLASSROOM_BLANK = BLOCKS.register("classroom_blackboard_blank",
            () -> new ClassroomBoardBlock(wood().noOcclusion(), true));
    private static final Ref<StationSignBlock> STATION_SIGN = BLOCKS.register("tram_station_name_sign",
            () -> new StationSignBlock(decoration(), false));
    private static final Ref<StationSignBlock> HANGING_STATION_SIGN = BLOCKS.register("tram_station_name_sign_hanging",
            () -> new StationSignBlock(decoration(), true));
    public static final Ref<BlockEntityType<Trueno.Hinges>> TRUENO_BE =
            BLOCK_ENTITY_TYPES.register("ae86_hinges", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(Trueno.Hinges::new,
                    BLOCKS_BY_ID.get("ae86_trueno").get()).build());
    public static final Ref<BlockEntityType<BoardBlockEntity>> BOARD_BE =
            BLOCK_ENTITY_TYPES.register("board", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(BoardBlockEntity::new,
                    BOARD_SIGN.get(), BOARD_BLACK.get(), BOARD_WHITE.get(), STANDING_BLACK.get(), STANDING_WHITE.get(),
                    CLASSROOM_BOARD.get(), CLASSROOM_BLANK.get(), STATION_SIGN.get(), HANGING_STATION_SIGN.get()).build());
    public static final Ref<BlockEntityType<com.l1ght.samidare.board.WritableSignBlockEntity>> WRITABLE_SIGN_BE =
            BLOCK_ENTITY_TYPES.register("writable_sign", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(com.l1ght.samidare.board.WritableSignBlockEntity::new,
                    BLOCKS_BY_ID.values().stream().map(Ref::get)
                            .filter(block -> block instanceof com.l1ght.samidare.board.WritableSignBlock).toArray(Block[]::new)).build());
    public static final Ref<BlockEntityType<DirectionBoardBlock.Entity>> DIRECTION_BOARD_BE =
            BLOCK_ENTITY_TYPES.register("direction_board", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(DirectionBoardBlock.Entity::new,
                    BLOCKS_BY_ID.values().stream().map(Ref::get)
                            .filter(DirectionBoardBlock.class::isInstance).toArray(Block[]::new)).build());
    public static final Ref<com.l1ght.samidare.screen.ScreenBlock> SHIBUYA_SCREEN = BLOCKS.register("shibuya_screen",
            () -> new com.l1ght.samidare.screen.ScreenBlock(decoration().lightLevel(state -> state.getValue(com.l1ght.samidare.screen.ScreenBlock.LIT) ? 12 : 0)));
    public static final Ref<BlockEntityType<com.l1ght.samidare.screen.ScreenBlockEntity>> SCREEN_BE =
            BLOCK_ENTITY_TYPES.register("screen", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(com.l1ght.samidare.screen.ScreenBlockEntity::new,
                    java.util.stream.Stream.concat(java.util.stream.Stream.of(SHIBUYA_SCREEN.get()), BLOCKS_BY_ID.values().stream().map(Ref::get)
                            .filter(block -> block instanceof com.l1ght.samidare.screen.BillboardBlock)).toArray(Block[]::new)).build());
    public static final Ref<com.l1ght.samidare.urban.UrbanBlock> URBAN_PART_CELL = BLOCKS.register("urban_part_cell",
            () -> new com.l1ght.samidare.urban.UrbanBlock(decoration(), "urban_part_cell"));
    public static final Ref<BlockEntityType<com.l1ght.samidare.urban.UrbanCell>> URBAN_CELL_BE =
            BLOCK_ENTITY_TYPES.register("urban_part_cell", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(com.l1ght.samidare.urban.UrbanCell::new,
                    java.util.stream.Stream.concat(java.util.stream.Stream.of(URBAN_PART_CELL.get()), BLOCKS_BY_ID.values().stream()
                            .map(Ref::get).filter(block -> block instanceof com.l1ght.samidare.urban.UrbanBlock))
                            .toArray(Block[]::new)).build());

    private SamidareContent() {}

    public static void register() {
        registerTabs();
        registerFloors();
        registerStreetAndRetail();
        registerExportedBlocks();
        registerPark();
        ParkEntrance.register();
        for (var spec : com.l1ght.samidare.city.CityFixtures.ALL) {
            registerBlock(spec.id(), () -> new com.l1ght.samidare.city.CityFixtureBlock(Tabletop.managed(spec.id()) ? decoration().dynamicShape() : decoration(), spec), spec.tab());
        }
        ShrineContent.register();
        JoineryContent.register();
        registerHeiseiFuturism();
        Tabletop.register();
        for (var plant : GardenPlants.ALL) {
            registerBlock(plant.id(), () -> plant.create(decoration()), "parks_sports");
        }
        registerBoardsAndItems();
        registerDirectionBoards();
        registerTramKit();
        com.l1ght.samidare.urban.UrbanParts.families().forEach((id, family) -> {
            if (family.nativeStates() == null) {
                var legacy = BLOCKS.register(id, () -> new com.l1ght.samidare.urban.UrbanBlock(decoration(), id));
                BLOCKS_BY_ID.put(id, legacy);
                ITEMS.register(id, () -> new com.l1ght.samidare.urban.UrbanBlock.ModuleItem(legacy.get()));
            }
        });
        com.l1ght.samidare.urban.StreetKit.blocks().forEach((id, spec) -> {
            if (spec.cube()) {
                registerBlock(id, () -> new Block(materialProperties(id)), spec.tab());
            } else {
                registerBlock(id, () -> new com.l1ght.samidare.urban.StreetBlock(spec.full() ? common() : decoration(), id, spec), spec.tab());
            }
        });
        for (String id : List.of("bogey_enoden", "bogey_n700s")) {
            var staticBogey = BLOCKS.register(id + "_static",
                    () -> new com.l1ght.samidare.block.RailBogeyBlock(decoration().sound(SoundType.METAL), id));
            BLOCKS_BY_ID.put(id + "_static", staticBogey);
            {
                var item = ITEMS.register(id, () -> new BlockItem(staticBogey.get(), com.l1ght.samidare.platform.Entries.item().useBlockDescriptionPrefix()));
                ITEMS_BY_ID.put(id, item);
                TAB_ITEMS.get("rail_trams").add(item);
            }
        }
        com.l1ght.samidare.item.TrainPlacer.register();
        com.l1ght.samidare.terminal.Terminals.register();
        com.l1ght.samidare.music.MusicPlayers.register();
        com.l1ght.samidare.school.SchoolCatalog.register();
        com.l1ght.samidare.home.HomeCatalog.register();
        com.l1ght.samidare.home.DistrictCatalog.register();
        BLOCKS.publish();
        ITEMS.publish();
        TABS.publish();
        BLOCK_ENTITY_TYPES.publish();
        ENTITIES.publish();
    }

    private static void registerDirectionBoards() {
        for (int width = 2; width <= 3; width++) {
            for (int height = 1; height <= width; height++) {
                int w = width, h = height;
                registerBlock("custom_direction_board_" + w + "x" + h,
                        () -> new DirectionBoardBlock(decoration().sound(SoundType.METAL), w, h), "signage");
            }
        }
    }

    private static void registerTabs() {
        for (String id : new String[]{"building_materials", "structure_exterior", "interior_finishes", "housing",
                "furniture", "kitchen_bath_appliances", "electronics", "lighting_electrical", "roads_traffic",
                "rail_trams", "municipal", "parks_sports", "industrial", "commerce", "schools", "medical_safety", "signage", "heisei_futurism"}) {
            TAB_ITEMS.put(id, new ArrayList<>());
            TABS.register("tab_" + id, () -> {
                var builder = net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab.builder().title(Component.translatable("itemGroup.samidare." + id))
                        .icon(() -> new ItemStack(TAB_ITEMS.get(id).getFirst().get()))
                        .displayItems((parameters, output) -> TAB_ITEMS.get(id).forEach(item -> {
                            if (com.l1ght.samidare.urban.StreetKit.legacyItem(item.getId().getPath())) return;
                            // Shelf stock is changed on the placed shelf, not bought as separate items.
                            output.accept(item.get());
                        }));
                return builder.build();
            });
        }
    }

    private static void registerFloors() {
        for (String[] material : FloorMaterials.ALL) {
            String id = material[0];
            Ref<Block> base = BLOCKS.register(id, () -> new Block(materialProperties(id)));
            BLOCKS_BY_ID.put(id, base);
            addItem(id, base, FloorMaterials.tab(id));
            Ref<SlabBlock> slab = BLOCKS.register(id + "_slab", () -> new SlabBlock(materialProperties(id)));
            addItem(id + "_slab", slab, FloorMaterials.tab(id));
            Ref<StairBlock> stairs = BLOCKS.register(id + "_stairs", () -> new StairBlock(base.get().defaultBlockState(), materialProperties(id)));
            addItem(id + "_stairs", stairs, FloorMaterials.tab(id));
            Ref<WallBlock> wall = BLOCKS.register(id + "_wall", () -> new WallBlock(materialProperties(id)));
            addItem(id + "_wall", wall, FloorMaterials.tab(id));
            Ref<FloorPlateBlock> plate = BLOCKS.register(id + "_plate", () -> new FloorPlateBlock(materialProperties(id)));
            addItem(id + "_plate", plate, FloorMaterials.tab(id));
            Ref<FloorColumnBlock> column = BLOCKS.register(id + "_column", () -> new FloorColumnBlock(materialProperties(id)));
            addItem(id + "_column", column, FloorMaterials.tab(id));
            Ref<FloorShapeBlock> coping = BLOCKS.register(id + "_coping", () -> new FloorShapeBlock(materialProperties(id), false, FloorShapeBlock.COPING));
            addItem(id + "_coping", coping, FloorMaterials.tab(id));
            Ref<FloorShapeBlock> skirting = BLOCKS.register(id + "_skirting", () -> new FloorShapeBlock(materialProperties(id), true, FloorShapeBlock.SKIRTING));
            addItem(id + "_skirting", skirting, FloorMaterials.tab(id));
            Ref<FloorShapeBlock> end = BLOCKS.register(id + "_end", () -> new FloorShapeBlock(materialProperties(id), false, FloorShapeBlock.END));
            addItem(id + "_end", end, FloorMaterials.tab(id));
        }
    }

    private static void registerHeiseiFuturism() {
        String tab = "heisei_futurism";
        registerBlock("aero_bubble_chair", () -> new AeroChairBlock(decoration().sound(SoundType.WOOD), true), tab);
        registerBlock("aero_drop_chair", () -> new AeroChairBlock(decoration().sound(SoundType.WOOD), false), tab);
        registerBlock("aero_jelly_glass", () -> new AeroJellyGlassBlock(decoration().strength(.3f).sound(SoundType.GLASS)), tab);
        for (String id : AURORA_GLASS) {
            registerBlock(id, () -> new AuroraPaneBlock(decoration().strength(.3f).sound(SoundType.GLASS)), tab);
        }
        registerBlock("aero_bar", () -> new AeroBarBlock.Straight(decoration().dynamicShape()), tab);
        registerBlock("aero_bar_corner", () -> new AeroBarBlock.Corner(decoration().dynamicShape()), tab);
        registerBlock("aero_jellyfish_lamp", () -> new PoweredDecorationBlock(
                decoration().dynamicShape().strength(.3f).sound(SoundType.GLASS)
                        .lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 10 : 0),
                Shape.b(2.5, 0, 2.5, 13.5, 2.22, 13.5), Shape.b(3, 2.22, 3.85, 13, 14.22, 12.15)), tab);
        registerBlock("aero_aquarium", () -> new AeroAquariumBlock(decoration().dynamicShape().strength(.3f).sound(SoundType.GLASS)), tab);
        registerBlock("aero_soda_glass", () -> new FacingBlock(decoration().noCollision().strength(.1f).sound(SoundType.GLASS),
                Shape.b(6.25, 0, 6.25, 9.75, 4.5, 9.75), Shape.b(7.5, 4.5, 7.3, 10.3, 5.8, 8.2)), tab);
        registerBlock("aero_jelly_glass_brick", () -> new TransparentBlock(decoration().strength(.3f).sound(SoundType.GLASS)), tab);
        registerBlock("aero_microcement", () -> new Block(common()), tab);
        for (String id : AERO_RIBBON_TILES) {
            registerBlock(id, () -> new FacingBlock(common(), Shape.b(0, 0, 0, 16, 16, 16)), tab);
        }
    }

    private static void registerStreetAndRetail() {
        registerBlock("konbini_shelf", () -> new ShelfBlock(wood().noOcclusion()), "commerce");
        registerBlock("konbini_cooler", () -> new CoolerBlock(decoration()), "commerce");
        registerBlock("konbini_counter", () -> new CounterBlock(wood().dynamicShape().noOcclusion()), "commerce");
        addItem("konbini_auto_door", AUTO_DOOR, "commerce");
        addItem("shibuya_screen", SHIBUYA_SCREEN, "signage");
        registerBlock("konbini_sliding_door", () -> new DoorBlock(decoration(), DoorBlock.Kind.SLIDING), "commerce");
        registerBlock("konbini_swing_door", () -> new DoorBlock(decoration(), DoorBlock.Kind.SWING), "commerce");
        registerBlock("konbini_window", () -> new WindowBlock(decoration()), "commerce");
        registerBlock("konbini_fascia", () -> new com.l1ght.samidare.block.konbini.FasciaBlock(decoration()), "commerce");
        registerBlock("konbini_fascia_logo", () -> new com.l1ght.samidare.block.konbini.FasciaBlock(decoration()), "commerce");
        registerBlock("konbini_register", () -> new CountertopApplianceBlock(common().dynamicShape(), CountertopApplianceBlock.Kind.REGISTER), "commerce");
        registerBlock("konbini_hot_case", () -> new CountertopApplianceBlock(decoration().dynamicShape(), CountertopApplianceBlock.Kind.HOT_CASE), "commerce");
        registerBlock("konbini_oden", () -> new CountertopApplianceBlock(decoration().dynamicShape(), CountertopApplianceBlock.Kind.ODEN), "commerce");
        registerBlock("vending_drink_1x2", () -> new DrinkVendingBlock(decoration(), DrinkVendingBlock.Model.NARROW), "municipal");
        registerBlock("vending_coffee_1x2", () -> new DrinkVendingBlock(decoration(), DrinkVendingBlock.Model.COFFEE), "municipal");
        registerBlock("vending_drink_2x2", () -> new DrinkVendingBlock(decoration(), DrinkVendingBlock.Model.WIDE), "municipal");
        registerBlock("vending_snack_2x2", () -> vending(2), "municipal");
        Drink.register();
        registerBlock("rail_red_straight", () -> new RedRailBlock(decoration(), RedRailBlock.Part.STRAIGHT), "roads_traffic");
        registerBlock("rail_red_ramp", () -> new RampRailBlock(decoration()), "roads_traffic");
        registerBlock("rail_red_end_left", () -> new RedRailBlock(decoration(), RedRailBlock.Part.LEFT), "roads_traffic");
        registerBlock("rail_red_end_right", () -> new RedRailBlock(decoration(), RedRailBlock.Part.RIGHT), "roads_traffic");
        registerBlock("street_light_base", () -> new FacingBlock(common(), Shape.b(2, 0, 2, 14, 3, 14)), "lighting_electrical");
        registerBlock("street_light_pole", () -> new com.l1ght.samidare.block.SignalMountBlock.Pole(decoration(), true), "lighting_electrical");
        registerBlock("street_light_head", () -> new StreetLampBlock(decoration()), "lighting_electrical");
        registerBlock("street_guardrail", () -> new GuardrailBlock(common()), "roads_traffic");
        registerBlock("street_bin_sorted", () -> new OpenBinBlock(decoration().sound(SoundType.METAL),
                Shape.b(.52, 0, 2.91, 15.48, 14.04, 13.14)), "municipal");
        registerBlock("dumpster_green", () -> LiddedBinBlock.dumpster(decoration().sound(SoundType.METAL)), "municipal");
        registerBlock("wastebasket_plastic_mesh", () -> new OpenBinBlock(decoration().sound(SoundType.WOOD),
                Shape.b(3.2, 0, 3.2, 12.8, 8.48, 12.8), Shape.b(2.86, 8.48, 2.86, 13.14, 9.1, 13.14)), "furniture");
        registerBlock("trash_can_galvanized", () -> LiddedBinBlock.galvanized(decoration().sound(SoundType.METAL)), "municipal");
        registerBlock("trash_can_stainless", () -> new OpenBinBlock(decoration().sound(SoundType.METAL),
                Shape.b(4.27, 0, 4.27, 11.73, .59, 11.73),
                Shape.b(4.46, .59, 4.46, 11.54, 14.36, 11.54),
                Shape.b(4.17, 14.36, 4.17, 11.83, 14.91, 11.83)), "municipal");
        registerBlock("recycling_bin_bottles", () -> new OpenBinBlock(decoration(),
                Shape.b(2.55, 0, 3.25, 13.45, 10.66, 13.12),
                Shape.b(2.55, 10.66, 5.95, 13.45, 12.20, 13.12),
                Shape.b(2.55, 12.20, 9.16, 13.45, 14.68, 13.12)), "municipal");
        registerBlock("konbini_cup_recycler", () -> LiddedBinBlock.cupRecycler(decoration().sound(SoundType.METAL)), "commerce");
        registerBlock("station_recycling_cabinet", () -> OpenBinBlock.station(decoration().sound(SoundType.METAL)), "rail_trams");
        registerBlock("park_litter_bin", () -> new OpenBinBlock(decoration().sound(SoundType.METAL),
                Shape.b(2.07, 0, 2.07, 13.93, 11.19, 13.93),
                Shape.b(2.76, 11.19, 6.47, 3.34, 15.04, 9.53),
                Shape.b(12.66, 11.19, 6.47, 13.24, 15.04, 9.53),
                Shape.b(1.79, 15.04, 1.79, 14.21, 15.57, 14.21)), "parks_sports");
        registerBlock("school_paper_recycling_bin", () -> new OpenBinBlock(decoration().sound(SoundType.METAL),
                Shape.b(1.56, 0, 3.45, 14.44, 7.22, 12.39),
                Shape.b(1.56, 7.22, 5.44, 14.44, 9.16, 12.39),
                Shape.b(1.56, 9.16, 9.31, 14.44, 11, 12.39)), "schools");
        registerBlock("clinic_pedal_bin", () -> LiddedBinBlock.clinic(decoration().sound(SoundType.METAL)), "medical_safety");
        registerBlock("shop_wheelie_bin", () -> LiddedBinBlock.wheelie(decoration()), "commerce");
        registerBlock("restroom_wall_bin", () -> LiddedBinBlock.restroom(decoration().sound(SoundType.METAL)), "municipal");
        registerBlock("postbox_red_pillar", () -> new MultiBlock(common(), 1, 2, Shape.b(2, 0, 3, 14, 32, 13)), "municipal");
        registerBlock("postbox_red_small", () -> new FacingBlock(common(), Shape.b(2, 2, 3, 14, 14, 13)), "municipal");
        registerBlock("paving_asphalt", () -> new Block(materialProperties("paving_asphalt")), "roads_traffic");
        registerBlock("paving_kerb", () -> new FacingBlock(common(), Shape.b(0, 0, 0, 16, 16, 16)), "roads_traffic");
        registerBlock("paving_tactile_guide", () -> new FacingBlock(common(), Shape.b(0, 0, 0, 16, 16, 16)), "roads_traffic");
        registerBlock("paving_tactile_warning", () -> new Block(materialProperties("paving_tactile_warning")), "roads_traffic");
        registerBlock("paving_kerb_ramp", () -> new FacingBlock(decoration(), Shape.b(0, 0, 0, 16, 15, 16)), "roads_traffic");
        registerBlock("storm_drain_inlet", () -> new com.l1ght.samidare.block.StormDrainBlock(decoration()), "roads_traffic");
        registerBlock("manhole_cover", () -> new ManholeBlock(decoration()), "roads_traffic");
    }

    private static void registerBoardsAndItems() {
        addItem("shop_signboard", BOARD_SIGN, "signage");
        addItem("blackboard_wall_panel", BOARD_BLACK, "schools");
        addItem("whiteboard_wall_panel", BOARD_WHITE, "schools");
        addItem("blackboard_standing", STANDING_BLACK, "schools");
        addItem("whiteboard_standing", STANDING_WHITE, "schools");
    }

    private static void registerTramKit() {
        for (String[] door : java.util.stream.Stream.concat(java.util.Arrays.stream(TramKit.DOOR_NAMES), java.util.Arrays.stream(ShinkansenKit.DOOR_NAMES)).toList()) {
            String id = door[0];
            String car = id.substring(0, id.lastIndexOf("_door")).replaceFirst("_cab$", "");
            String support = switch (id) {
                case "shinkansen_s0_cab_door" -> "shinkansen_s0_nose_z4_r0";
                case "shinkansen_n700s_cab_door" -> "shinkansen_n700s_nose_z7_r0";
                default -> null;
            };
            var sill = net.minecraft.resources.Identifier.fromNamespaceAndPath(Samidare.MOD_ID, car + "_side_skirt");
            var sills = support == null ? new net.minecraft.resources.Identifier[] {sill}
                    : new net.minecraft.resources.Identifier[] {sill,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath(Samidare.MOD_ID, support)};
            TRAM_DOORS.add(registerBlock(id, () -> new com.l1ght.samidare.block.TramDoorBlock(decoration(), sills), "rail_trams"));
        }
        for (String[] console : ShinkansenKit.CONSOLE_NAMES) {
            String id = console[0];
            registerBlock(id, () -> new com.l1ght.samidare.block.CabConsoleBlock(decoration().sound(SoundType.METAL),
                    id.equals("shinkansen_n700s_cab_console")), "rail_trams");
        }
    }

    private static void registerExportedBlocks() {
        for (var asset : ExportedBlocks.ALL) {
            switch (asset.id()) {
                case "classroom_blackboard" -> addItem(asset.id(), CLASSROOM_BOARD, asset.tab());
                case "classroom_blackboard_blank" -> addItem(asset.id(), CLASSROOM_BLANK, asset.tab());
                case "tram_station_name_sign" -> addItem(asset.id(), STATION_SIGN, asset.tab());
                case "tram_station_name_sign_hanging" -> addItem(asset.id(), HANGING_STATION_SIGN, asset.tab());
                default -> registerBlock(asset.id(), () -> exportedBlock(asset), asset.tab());
            }
        }
    }

    private static void registerPark() {
        var parts = GardenTrees.loadParts();
        for (var tree : GardenTrees.ALL) {
            var layout = java.util.Objects.requireNonNull(parts.get(tree.id()), tree.id());
            registerBlock(tree.id(), () -> new GardenTreeBlock(decoration().sound(SoundType.WOOD), layout), "parks_sports");
        }
        for (var fitting : ParkAssets.FITTINGS) {
            registerBlock(fitting.id(), () -> gardenFitting(fitting), "parks_sports");
        }
        for (var assembly : ParkAssets.ASSEMBLIES) {
            registerBlock(assembly.id(), () -> new ParkAssemblyBlock(decoration().sound(assembly.grounded()
                    ? SoundType.METAL : assembly.id().contains("_stone_") ? SoundType.STONE : SoundType.WOOD), assembly),
                    assembly.grounded() ? "industrial" : "parks_sports");
        }
        for (var material : GroundLitterBlock.Material.values()) {
            registerBlock(material.id(), () -> new GroundLitterBlock(decoration().mapColor(MapColor.PLANT)
                    .sound(SoundType.GRASS).instabreak().noCollision()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY), material), "parks_sports");
        }
    }

    private static Block gardenFitting(ParkAssets.Fitting fitting) {
        String id = fitting.id();
        var properties = decoration();
        if (id.contains("sleeper") || id.startsWith("garden_tree_support")) properties.sound(SoundType.WOOD);
        if (id.equals("garden_planting_soil")) properties.mapColor(MapColor.DIRT).sound(SoundType.GRAVEL);
        if (fitting.planter()) return new GardenPlanterBlock(properties, fitting.boxes(), id.startsWith("garden_pot_") ? 4.96 : 5.08);
        return new FacingBlock(properties, fitting.boxes());
    }

    private static final java.util.Set<String> SOLID = java.util.Set.of("roof_flat",
            "ceramic_siding_brick_corner_out", "ceramic_siding_stone_corner_out", "ceramic_siding_cutstone_corner_out",
            "ceramic_siding_stripe_corner_out", "concrete_fair_faced", "concrete_fair_faced_horizontal_seam",
            "concrete_fair_faced_vertical_seam", "concrete_fair_faced_floor_band", "concrete_fair_faced_patched",
            "concrete_fair_faced_stained", "concrete_fair_faced_rain_streaked", "retaining_wall_stone",
            "tram_grooved_rail_straight");

    private static Block exportedBlock(ExportedBlocks.Asset asset) {
        var properties = decoration();
        if (Tabletop.managed(asset.id())) properties.dynamicShape();
        if (asset.id().equals("balcony_floor"))
            return new com.l1ght.samidare.block.BalconyDeckBlock(properties, asset.boxes());
        if (asset.id().equals("balcony_floor_drain"))
            return new com.l1ght.samidare.block.BalconyDeckBlock.Drain(properties, asset.boxes());
        if (ExportedBlocks.concreteJoin(asset.id())) {
            if (asset.id().startsWith("concrete_fair_faced_column"))
                return new com.l1ght.samidare.block.ConcreteJoinBlock.Column(properties, asset.boxes());
            return new com.l1ght.samidare.block.ConcreteJoinBlock(properties,
                    asset.id().startsWith("concrete_fair_faced_beam"), asset.boxes());
        }
        if (Motorcycle.IDS.contains(asset.id())) return new Motorcycle(properties.sound(SoundType.METAL), asset.id());
        if (Bicycle.IDS.contains(asset.id())) return new Bicycle(properties.sound(SoundType.METAL),asset.id());
        if (asset.id().equals("bicycle_rack")) return new BicycleRack(properties,asset.boxes());
        if (asset.id().equals("bicycle_shelter")) return new BicycleRack.Shelter(properties.dynamicShape(),index -> exportedBoxes(asset,index));
        if (asset.id().equals("ae86_trueno")) return new Trueno(properties.noOcclusion());
        var appliance = ApplianceBlocks.create(asset, properties);
        if (appliance != null) return appliance;
        if (com.l1ght.samidare.block.RoadSignBlock.handles(asset.id(), asset.family())) {
            boolean sideArm = asset.id().equals("road_sign_no_parking_mount");
            return new com.l1ght.samidare.block.RoadSignBlock(properties, sideArm,
                    sideArm ? new double[][]{Shape.b(3.5, 3.5, 6.8, 12.5, 12.5, 8.6)} : asset.boxes());
        }
        var seat = UsableFurnitureBlock.seat(asset.id());
        String control = UsableFurnitureBlock.control(asset.id());
        if (asset.id().equals("fan_desk")) return new com.l1ght.samidare.block.FanBlock(properties, false, asset.boxes());
        if (asset.id().equals("air_conditioner_outdoor")) return new com.l1ght.samidare.block.FanBlock.Outdoor(properties);
        if (asset.id().equals("ac_bracket") || asset.id().equals("ac_bracket_graphite") || asset.id().equals("plinth_ac"))
            return new com.l1ght.samidare.block.AcSupportBlock(properties, asset.id().equals("plinth_ac"));
        if (asset.id().equals("balcony_ac_plinth"))
            return new com.l1ght.samidare.block.AcSupportBlock(properties, true, true);
        if (asset.id().startsWith("downpipe_") || asset.id().startsWith("wall_base_sleeve") || asset.id().equals("gutter_outlet"))
            return com.l1ght.samidare.block.DownpipeBlock.create(properties, asset.id(), asset.boxes());
        if (asset.id().startsWith("rail_crossing_barrier") || asset.id().startsWith("rail_crossing_warning_light"))
            return new com.l1ght.samidare.block.CrossingBlock(properties, asset.id().equals("rail_crossing_barrier"), asset.boxes());
        if (asset.id().equals("rail_ticket_gate"))
            return new com.l1ght.samidare.block.TicketGateBlock(properties, asset.boxes());
        if (asset.id().equals("road_signal_pole")) return new com.l1ght.samidare.block.SignalMountBlock.Pole(properties);
        if (asset.id().equals("road_signal_controller"))
            return new com.l1ght.samidare.block.SignalButtonBlock(properties, true, asset.boxes());
        if (asset.id().equals("road_signal_vehicle") || asset.id().equals("road_signal_pedestrian"))
            return new com.l1ght.samidare.block.RoadSignalBlock(properties, asset.id().equals("road_signal_pedestrian"), asset.boxes());
        if (asset.id().equals("road_signal_button"))
            return new com.l1ght.samidare.block.SignalButtonBlock(properties, asset.boxes());
        if (asset.id().equals("parking_barrier_gate"))
            return new com.l1ght.samidare.block.ParkingGateBlock(properties, asset.boxes());
        if (asset.id().equals("municipal_info_screen"))
            return new com.l1ght.samidare.block.InfoScreenBlock(properties.lightLevel(s -> 7), asset.boxes());
        if (asset.id().equals("seawall_pipe_fence")) return new com.l1ght.samidare.block.SeawallFenceBlock(properties);
        if (asset.id().equals("shower_fixture")) return new com.l1ght.samidare.block.ShowerBlock(properties, asset.boxes());
        if (TramKit.bench(asset.id())) {
            boolean driver = com.l1ght.samidare.block.CabSeat.isDriverSeat(asset.id());
            return new UsableFurnitureBlock.Line(properties, new UsableFurnitureBlock.Seat(.45, driver ? .5 : .45), asset.boxes(), driver);
        }
        if (asset.light() > 0 && asset.style() == ExportedBlocks.Style.LINE) properties.lightLevel(s -> asset.light());
        if (seat != null) return switch (asset.style()) {
            case LINE -> new UsableFurnitureBlock.Line(properties, seat, asset.boxes());
            case CORNER -> new UsableFurnitureBlock.Corner(properties, seat, asset.boxes());
            default -> new UsableFurnitureBlock.Single(properties, seat, asset.boxes());
        };
        if (control != null) return asset.style() == ExportedBlocks.Style.ROWS
                ? new UsableFurnitureBlock.TallAppliance(properties, control, index -> exportedBoxes(asset, index))
                : new UsableFurnitureBlock.Appliance(properties.lightLevel(state ->
                    control.equals("gas") && state.getValue(BlockStateProperties.LIT) ? 4 : 0), control, asset.boxes());
        if (com.l1ght.samidare.block.MeshTransitionPostBlock.handles(asset.id()))
            return new com.l1ght.samidare.block.MeshTransitionPostBlock(properties.sound(SoundType.METAL), asset.id(), asset.height());
        if (com.l1ght.samidare.block.MeshTerminalBlock.handles(asset.id()))
            return new com.l1ght.samidare.block.MeshTerminalBlock(properties, asset.id(), asset.height());
        int shelterColumn = BusShelterBlock.moduleColumn(asset.id());
        if (shelterColumn >= 0) return new BusShelterBlock(properties, shelterColumn);
        var accessory = com.l1ght.samidare.block.MountedFittingBlock.Kind.forId(asset.id());
        if (accessory != null) return new com.l1ght.samidare.block.MountedFittingBlock(properties, accessory, asset.boxes());
        if (asset.id().startsWith("konbini_fascia_"))
            return new com.l1ght.samidare.block.WallFixtureBlock(properties, asset.id().endsWith("_corner"), asset.boxes());
        if (asset.id().startsWith("green_mesh_") && asset.id().endsWith("_post")) {
            return new MeshPostBlock(properties, asset.id(), asset.boxes());
        }
        if (asset.id().startsWith("restaurant_noren_menu_"))
            return new com.l1ght.samidare.board.MenuNorenBlock(properties, asset.boxes()[0], asset.id().endsWith("_indigo"));
        if (com.l1ght.samidare.board.WritableSignBlock.writable(asset.id())) {
            boolean powered = asset.style() == ExportedBlocks.Style.POWERED;
            if (powered) properties.lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? asset.light() : 0);
            boolean tofu = com.l1ght.samidare.board.WritableSignBlock.TOFU.equals(asset.id());
            if (tofu) properties.lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? asset.light() : 0);
            var run = tofu || asset.id().equals("shop_sign_horizontal") ? com.l1ght.samidare.board.WritableSignBlock.Run.HORIZONTAL
                    : asset.id().equals("shop_sign_vertical") ? com.l1ght.samidare.board.WritableSignBlock.Run.VERTICAL
                    : com.l1ght.samidare.board.WritableSignBlock.Run.NONE;
            return new com.l1ght.samidare.board.WritableSignBlock(properties, run, powered || tofu, asset.boxes()[0]).plane(asset.id());
        }
        switch (asset.id()) {
            case "rail_ballast_track": return new FacingBlock.Extrusion(properties, false, asset.boxes());
            case "alc_white_vjoint", "alc_beige_vjoint": return new FacingBlock.Extrusion(properties, true, asset.boxes());
            case "flat_roof_coping": return new FacingBlock.Coping(properties, asset.boxes());
            case "phone_booth": return new com.l1ght.samidare.block.PhoneBoothBlock(properties);
            case "konbini_freezer": return new com.l1ght.samidare.block.konbini.FreezerBlock(properties);
            case "dining_table": return new DiningTableBlock(properties);
            case "bus_stop_shelter": return new BusShelterBlock(properties);
            case "street_notice_board", "bus_stop_sign":
                return new ResizedSignBlock(properties, asset.width(), asset.height(),
                        index -> exportedBoxes(asset, index));
            case "television_3x2", "television_wall_3x2":
                return new LargeTelevisionBlock(properties, asset.id().equals("television_wall_3x2"));
            case "bathtub": return new BathtubBlock(properties, ExportedBlocks.footprint(asset), asset.boxes()[0]);
            case "bed", "bed_double": return new FurnitureBedBlock(properties, ExportedBlocks.footprint(asset), asset.boxes()[0]);
        }
        return switch (asset.style()) {
            case SINGLE -> com.l1ght.samidare.block.RoofBlock.ridge(asset.id())
                    ? new com.l1ght.samidare.block.RoofBlock.Ridge(properties, asset.id(), asset.boxes())
                    : com.l1ght.samidare.block.RoofBlock.roof(asset.id())
                    ? new com.l1ght.samidare.block.RoofBlock(properties, asset.id(), asset.boxes())
                    : new FacingBlock(SOLID.contains(asset.id()) ? common() : properties, asset.boxes());
            case THIN -> asset.id().contains("_noren") ? new com.l1ght.samidare.block.NorenBlock((asset.id().endsWith("_backlit")
                    ? properties.lightLevel(s -> 10) : properties).noCollision(), asset.boxes())
                    : new FacingBlock(properties.noCollision(), asset.boxes());
            case POWERED -> new PoweredDecorationBlock(properties.lightLevel(state ->
                    state.getValue(BlockStateProperties.LIT) ? asset.light() : 0), asset.id().equals("television_wall"), asset.boxes());
            case LINE -> asset.id().equals("curtain_wall_glass") ? new com.l1ght.samidare.block.EdgeLineBlock.CurtainWall(
                            properties.sound(SoundType.GLASS), asset.boxes())
                    : asset.id().equals("danchi_corridor_railing") || asset.id().equals("danchi_corridor_glass_panel")
                    ? new com.l1ght.samidare.block.EdgeLineBlock(properties,
                            com.l1ght.samidare.block.EdgeLineBlock.Kind.CORRIDOR, asset.boxes())
                    : asset.id().equals("station_platform_wall") ? new com.l1ght.samidare.block.EdgeLineBlock(
                            properties.sound(SoundType.METAL), com.l1ght.samidare.block.EdgeLineBlock.Kind.PLATFORM_WALL, asset.boxes())
                    : asset.id().equals("office_desk") ? new com.l1ght.samidare.block.OfficeDeskBlock(properties)
                    : asset.id().equals("kerb_gutter") ? new com.l1ght.samidare.block.KerbGutterBlock(properties)
                    : com.l1ght.samidare.block.RoofBlock.roof(asset.id())
                    ? new com.l1ght.samidare.block.RoofBlock.Line(properties, asset.id(), asset.boxes())
                    : asset.id().startsWith("shinkansen_") ? new ConnBlock.Fixed(properties,
                            asset.id().endsWith("_ceiling_light"), ShinkansenNose.withSinglePanel(asset.id(), asset.boxes()))
                    : asset.family().startsWith("rail/") ? new com.l1ght.samidare.block.RailLineBlock(properties,
                            com.l1ght.samidare.block.RailLineBlock.hasSinglePost(asset.id())
                                    ? Shape.b(6.9, 0, 6.7, 9.1, asset.boxes()[0][4], 9.3) : null,
                            asset.boxes())
                    : new ConnBlock(properties, asset.boxes());
            case CORNER -> new CounterBlock(properties, asset.boxes());
            case ROWS, GRID -> com.l1ght.samidare.screen.BillboardBlock.plane(asset.id()) != null
                    ? com.l1ght.samidare.screen.BillboardBlock.create(properties, asset.width(), asset.height(),
                            index -> exportedBoxes(asset, index), com.l1ght.samidare.screen.BillboardBlock.plane(asset.id()))
                    : asset.id().equals("storage_cabinet")
                    ? new CoolerBlock(properties, new double[][]{Shape.b(0, 0, 0, 16, 32, 16)})
                    : new ExportedMultiBlock(asset.id().equals("plaza_lamp")
                            ? properties.lightLevel(state -> com.l1ght.samidare.block.MultiBlock.rowOf(state) == 2 ? 15 : 0) : properties,
                            asset.width(), asset.height(), index -> exportedBoxes(asset, index));
            case GATE -> {
                var gate = asset.id().equals("door_lockable") ? new ExportedMultiBlock.Lockable(properties)
                        : asset.id().equals("door_sliding_automatic")
                        ? new com.l1ght.samidare.block.konbini.ResidentialAutoDoorBlock(properties)
                        : asset.id().equals("door_senbon_koshi") ? new ExportedMultiBlock.Lit(properties.lightLevel(state ->
                        state.getValue(BlockStateProperties.LIT) ? 12 : 0))
                        : asset.id().equals("garbage_station") ? new HousingGateBlock.GarbageStation(properties)
                        : asset.tab().equals("housing") && asset.family().equals("home")
                        ? new HousingGateBlock(properties, asset.id(), asset.height())
                        : asset.id().equals("green_mesh_gate") ? new ExportedMultiBlock.Gate(properties, 1, 1)
                                .mesh(ConnectedPanelBlock.Mesh.GREEN).opened(
                                Shape.b(0, 0, 7.2, 1.6, 15.8, 8.8), Shape.b(.96, .8, 8.45, 3.08, 15.2, 21.95))
                        : asset.family().startsWith("rail/fence_") ? new com.l1ght.samidare.block.TimberFenceGateBlock(
                                properties, asset.id(), asset.height(), asset.boxes())
                        : asset.family().equals("door") || asset.id().equals("restaurant_service_door")
                        ? new com.l1ght.samidare.block.BuildingDoorBlock(properties, asset.width(),
                                com.l1ght.samidare.block.BuildingDoorBlock.Kind.forId(asset.id()))
                        : new ExportedMultiBlock.Gate(properties, asset.width(), asset.height()).mesh(ConnectedPanelBlock.Mesh.of(asset.id()));
                yield switch (asset.id()) {
                    case "residential_entry_door", "door_sugi", "door_wood_grille", "door_senbon_koshi",
                         "door_toilet", "door_double" -> gate.woodenSound();
                    default -> gate;
                };
            }
            case PLANAR -> new PlanarMultiBlock(asset.id().equals("parking_bay_marking_accessible")
                    ? properties.noCollision() : properties, ExportedBlocks.footprint(asset),
                    !asset.id().startsWith("tram_grooved_rail_curve"), asset.boxes()[0]);
            case PANE -> ConnectedPanelBlock.shiftable(asset.id(), asset.family())
                    ? new com.l1ght.samidare.block.ShiftPanelBlock(properties, asset.id(), asset.height(), asset.boxes())
                    : new ConnectedPanelBlock(properties, asset.height(), ConnectedPanelBlock.isGlassPanel(asset.id()), false,
                            asset.id().equals("ball_net_single"), ConnectedPanelBlock.Mesh.of(asset.id()), asset.boxes());
            case CONE -> new ConnectedPanelBlock(properties, 1, false, true, asset.boxes());
            case PAINT -> new ColorMultiBlock(properties, 1, 1, asset.boxes());
            case RUN_GATE -> new SchoolGateBlock(properties);
            case NOTICE -> new NoticeBoardBlock(properties, asset.boxes());
            case PARASOL -> new com.l1ght.samidare.block.ParasolBlock(properties);
            case TRAM -> new com.l1ght.samidare.block.TramCarBlock(properties, asset.id().endsWith("_middle"));
            case REVOLVE -> new com.l1ght.samidare.block.RevolvingDoorBlock(properties);
        };
    }

    private static double[][] exportedBoxes(ExportedBlocks.Asset asset, int index) {
        int row = index / asset.width(), col = index % asset.width();
        return switch (asset.id()) {
            case "tokonoma" -> tokonomaBoxes(row);
            case "plaza_lamp" -> new double[][]{row == 0 ? Shape.b(4.6, 0, 4.6, 11.4, 16, 11.4)
                    : row == 1 ? Shape.b(6.65, 0, 6.65, 9.35, 16, 9.35)
                    : Shape.b(4.3, 0, 4.3, 11.7, 16, 11.7)};
            case "bus_stop_sign" -> new double[][]{row == 0 ? Shape.b(6.8, 0, 6.8, 9.2, 16, 9.2)
                    : Shape.b(2, 0, 7.05, 14, 16, 8.95)};
            case "bathroom_vanity" -> new double[][]{row == 0 ? Shape.b(0, 0, 2.65, 16, 16, 16)
                    : Shape.b(0, 0, 9, 16, 16, 16)};
            case "street_notice_board" -> row == 0
                    ? new double[][]{Shape.b(col == 0 ? .8 : 11.5, 0, 5.2, col == 0 ? 4.5 : 15.2, 16, 10.4),
                            Shape.b(col == 0 ? 3.95 : 0, 6, 7.6, col == 0 ? 16 : 12.05, 6.8, 8.8)}
                    : new double[][]{Shape.b(0, 0, 5.2, 16, 10, 10.4), Shape.b(0, 10, 2.4, 16, 12.1, 12.4)};
            default -> asset.boxes();
        };
    }

    private static double[][] tokonomaBoxes(int row) {
        return new double[][]{
                row == 0 ? Shape.b(0, 0, 2.2, 16, 2.35, 16) : Shape.b(0, 15.28, 2.2, 16, 16, 16),
                Shape.b(0, 0, 15.26, 16, 16, 16),
                Shape.b(0, 0, 2.24, .86, 16, 15.26),
                Shape.b(.43, 0, 2.24, 1.91, 16, 3.74),
                Shape.b(15.32, 0, 2.24, 16, 16, 15.26)
        };
    }

    public static <T extends Block> Ref<T> registerBlock(String id, java.util.function.Supplier<T> block, String tab) {
        Ref<T> registered = BLOCKS.register(id, block);
        addItem(id, registered, tab);
        return registered;
    }

    private static <T extends Block> void addItem(String id, Ref<T> block, String tab) {
        BLOCKS_BY_ID.put(id, block);
        Ref<BlockItem> item = ITEMS.register(id, () -> {
            Block value = block.get();
            if (value instanceof com.l1ght.samidare.urban.StreetBlock street) return street.createItem();
            if (value instanceof Bicycle bike) return new Bicycle.Item(bike);
            if (value instanceof Motorcycle bike) return new Motorcycle.Item(bike);
            if (value instanceof com.l1ght.samidare.music.TurntableBlock deck) return new BlockItem(deck, com.l1ght.samidare.platform.Entries.item().useBlockDescriptionPrefix()) {
                @Override public void appendHoverText(net.minecraft.world.item.ItemStack stack, Item.TooltipContext context,
                        net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<net.minecraft.network.chat.Component> lines,
                        net.minecraft.world.item.TooltipFlag flags) {
                    super.appendHoverText(stack, context, display, lines, flags);
                    com.l1ght.samidare.music.TurntableBlock.appendDeckTips(stack, context, display, lines, flags);
                }
            };
            if (value instanceof MultiBlock multi) return new MultiBlockItem(multi);
            if (value instanceof GroundLitterBlock litter) return new GroundLitterBlock.LitterItem(litter);
            if (value instanceof com.l1ght.samidare.block.ParkAccessRailBlock rail) return new com.l1ght.samidare.block.ParkAccessRailBlock.RailItem(rail);
            if (value instanceof net.minecraft.world.level.block.DoorBlock door) return new com.l1ght.samidare.placement.BuildItem(door);
            return com.l1ght.samidare.tabletop.Tabletop.PROPS.contains(id)
                    ? new com.l1ght.samidare.placement.BuildItem(block.get()) : new BlockItem(block.get(), com.l1ght.samidare.platform.Entries.item().useBlockDescriptionPrefix());
        });
        ITEMS_BY_ID.put(id, item);
        if (tab != null) TAB_ITEMS.get(tab).add(item);
    }

    private static BlockBehaviour.Properties materialProperties(String id) {
        return FloorMaterials.wood(id) ? wood() : common();
    }

    private static BlockBehaviour.Properties common() {
        return com.l1ght.samidare.platform.Entries.block().mapColor(MapColor.STONE).strength(1.5f, 6f).sound(SoundType.STONE);
    }

    private static BlockBehaviour.Properties decoration() {
        return common().noOcclusion().isViewBlocking((state, level, pos) -> false);
    }

    private static ColorMultiBlock vending(int width) {
        return new ColorMultiBlock(decoration(), width, 2, Shape.b(width == 2 ? -15 : -.5, 0, 3.1,
                width == 2 ? 15 : 16.5, 30, 15.9));
    }

    private static BlockBehaviour.Properties wood() {
        return com.l1ght.samidare.platform.Entries.block().mapColor(MapColor.WOOD).strength(2f, 3f).sound(SoundType.WOOD);
    }

}
