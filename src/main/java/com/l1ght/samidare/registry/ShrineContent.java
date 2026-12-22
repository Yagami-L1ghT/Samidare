package com.l1ght.samidare.registry;

import com.l1ght.samidare.platform.Entries;
import com.l1ght.samidare.platform.Entries.Ref;
import com.google.gson.Gson;
import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.ParkAssemblyBlock;
import com.l1ght.samidare.shrine.EmaWallBlock;
import com.l1ght.samidare.shrine.EmaWallBlockEntity;
import com.l1ght.samidare.shrine.FortuneRackEntity;
import com.l1ght.samidare.shrine.ShrineBoundaryBlock;
import com.l1ght.samidare.shrine.ShrineItems;
import com.l1ght.samidare.shrine.ShrinePackets;
import com.l1ght.samidare.shrine.ShrineRitualBlock;
import com.l1ght.samidare.shrine.ShrineRoofBlock;
import com.l1ght.samidare.shrine.ShrineRopeBlock;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class ShrineContent {
    public static final String EMA_WALL = "shrine_ema_wall";
    public static final String FORTUNE_RACK = "shrine_omikuji_rack";
    private static final String TAB = "parks_sports";

    public enum Kind {
        WALL, FACING, SOLID, OFFERING, FORTUNE, BELL, INCENSE, LANTERN, BASIN, RACK, ROOF, BOULDER, ROPE,
        PERIMETER_WALL, PERIMETER_CORNER, PERIMETER_POST
    }
    public enum Material {
        TIMBER(MapColor.WOOD, SoundType.WOOD), VERMILION(MapColor.COLOR_RED, SoundType.WOOD),
        STONE(MapColor.STONE, SoundType.STONE), PLASTER(MapColor.TERRACOTTA_WHITE, SoundType.STONE),
        TILE(MapColor.DEEPSLATE, SoundType.DEEPSLATE_TILES), BRONZE(MapColor.COLOR_BROWN, SoundType.COPPER),
        ROPE(MapColor.SAND, SoundType.WOOL);

        private final MapColor color;
        private final SoundType sound;

        Material(MapColor color, SoundType sound) {
            this.color = color;
            this.sound = sound;
        }

        public boolean usesAxe() {
            return this == TIMBER || this == VERMILION;
        }
    }

    public record Fixture(String id, Kind kind, Material material, ParkAssets.Label name, double[][] boxes, double[][] infill,
                          List<ParkAssets.Part> parts) {
        Block create() {
            var properties = com.l1ght.samidare.platform.Entries.block().mapColor(material.color).sound(material.sound).strength(1.5f, 6);
            if (kind != Kind.SOLID) properties.noOcclusion().isViewBlocking((state, level, pos) -> false);
            return switch (kind) {
                case WALL -> new EmaWallBlock(properties, boxes);
                case FACING -> new FacingBlock(properties, boxes);
                case SOLID -> new Block(properties);
                case OFFERING, FORTUNE, BELL -> new ShrineRitualBlock(properties, kind, boxes);
                case INCENSE, LANTERN -> new ShrineRitualBlock.Lit(properties.lightLevel(state ->
                        state.getValue(ShrineRitualBlock.Lit.LIT) ? (kind == Kind.INCENSE ? 3 : 13) : 0), kind, boxes);
                case BASIN -> new ShrineRitualBlock.Basin(properties, boxes);
                case RACK -> new ShrineRitualBlock.FortuneRack(properties, boxes);
                case ROOF -> new ShrineRoofBlock(properties, boxes, infill);
                case BOULDER -> new ParkAssemblyBlock(properties, new ParkAssets.Assembly(id, name, "shrine", 3, true,
                        List.of(new ParkAssets.Form(0, ParkAssets.Rail.NONE, false, id + "_item", parts))));
                case ROPE -> new ShrineRopeBlock(properties.strength(.5f).noCollision(), boxes);
                case PERIMETER_WALL -> new ShrineBoundaryBlock(properties, ShrineBoundaryBlock.Form.STRAIGHT);
                case PERIMETER_CORNER -> new ShrineBoundaryBlock(properties, ShrineBoundaryBlock.Form.CORNER);
                case PERIMETER_POST -> new ShrineBoundaryBlock.Post(properties);
            };
        }
    }

    private record Assets(List<Fixture> fixtures, Map<String, ParkAssets.Label> text) {}
    private static final Assets ASSETS = load();
    public static final List<Fixture> FIXTURES = ASSETS.fixtures();
    public static final Map<String, ParkAssets.Label> TEXT = ASSETS.text();
    private static final Entries<DataComponentType<?>> COMPONENTS =
            new Entries<>(net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE);
    public static final Ref<DataComponentType<ShrineItems.Wish>> WISH =
            COMPONENTS.register("ema_wish", () -> DataComponentType.<ShrineItems.Wish>builder().persistent(ShrineItems.Wish.CODEC)
                    .networkSynchronized(ShrineItems.Wish.STREAM_CODEC).build());
    public static final Ref<BlockEntityType<EmaWallBlockEntity>> EMA_WALL_BE =
            SamidareContent.BLOCK_ENTITY_TYPES.register("shrine_ema_wall", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(
                    EmaWallBlockEntity::new, SamidareContent.BLOCKS_BY_ID.get(EMA_WALL).get()).build());
    public static final Ref<BlockEntityType<FortuneRackEntity>> FORTUNE_RACK_BE =
            SamidareContent.BLOCK_ENTITY_TYPES.register(FORTUNE_RACK, () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(
                    FortuneRackEntity::new, SamidareContent.BLOCKS_BY_ID.get(FORTUNE_RACK).get()).build());
    public static final Ref<ShrineItems.Ema> EMA = item("shrine_ema", ShrineItems.Ema::new);
    public static final Ref<Item> COIN = item("shrine_copper_coin", () -> new Item(com.l1ght.samidare.platform.Entries.item()));
    public static final Ref<Item> INCENSE = item("shrine_incense", () -> new Item(com.l1ght.samidare.platform.Entries.item()));

    public static void register() {
        for (var fixture : FIXTURES) SamidareContent.registerBlock(fixture.id(), fixture::create, TAB);
        for (var grade : ShrineItems.Grade.values()) item(grade.id(), () -> new ShrineItems.Omikuji(grade));
        COMPONENTS.publish();
    }

    private static <T extends Item> Ref<T> item(String id, Supplier<T> factory) {
        Ref<T> item = SamidareContent.ITEMS.register(id, factory);
        SamidareContent.ITEMS_BY_ID.put(id, item);
        SamidareContent.TAB_ITEMS.get(TAB).add(item);
        return item;
    }

    private static Assets load() {
        var source = ShrineContent.class.getResourceAsStream("/assets/samidare/shrine_fixtures.json");
        try (var reader = new InputStreamReader(Objects.requireNonNull(source, "shrine_fixtures.json"), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Assets.class);
        } catch (java.io.IOException failure) {
            throw new IllegalStateException("Cannot read shrine fixtures", failure);
        }
    }

    private ShrineContent() {}
}
