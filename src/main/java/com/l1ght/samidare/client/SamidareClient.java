package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.BasinWater;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.registry.FloorMaterials;
import com.l1ght.samidare.registry.SamidareContent;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class SamidareClient {
    public static final KeyMapping.Category KEY_GROUP = new KeyMapping.Category(Identifier.fromNamespaceAndPath("samidare", "samidare"));
    @SubscribeEvent public static void category(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event) {
        event.registerCategory(KEY_GROUP);
    }
    public record ShelfGoods() implements net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty {
        public static final com.mojang.serialization.MapCodec<ShelfGoods> CODEC = com.mojang.serialization.MapCodec.unit(new ShelfGoods());
        @Override public com.mojang.serialization.MapCodec<ShelfGoods> type() { return CODEC; }
        @Override public float get(net.minecraft.world.item.ItemStack stack, net.minecraft.client.multiplayer.ClientLevel level,
                net.minecraft.world.entity.ItemOwner player, int seed) {
            Props.Goods goods = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(Props.GOODS);
                return goods == null ? Props.Goods.DRINKS.ordinal() : goods.ordinal();
        }
    }

    @SubscribeEvent
    public static void shelfProperty(net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(SamidareContent.SHELF_GOODS, ShelfGoods.CODEC);
    }

    @SubscribeEvent
    public static void itemProperties(FMLClientSetupEvent event) {
        event.enqueueWork(com.l1ght.samidare.client.music.MusicClient::install);
    }

    @SubscribeEvent
    public static void fluidModels(RegisterFluidModelsEvent event) {
        event.register(BasinWaterRenderer.model(), BasinWater.WATER.get());
    }

    @SubscribeEvent
    public static void reload(AddClientReloadListenersEvent event) {
        event.addListener(net.minecraft.resources.Identifier.fromNamespaceAndPath("samidare", "board_graphics"), (ResourceManagerReloadListener) resources -> {
            BoardLayout.clear();
            DrawingAtlas.clear();
            BoardFonts.reload(resources);
            SignGlyphs.reload(resources);
            StationSignTexture.reload(resources);
            com.l1ght.samidare.client.music.TurntableRenderer.clearLabels();
        });
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SamidareContent.HOME_BE.get(), HomeRenderer::new);
        event.registerBlockEntityRenderer(SamidareContent.FAN_BE.get(), FanRenderer::new);
        event.registerBlockEntityRenderer(SamidareContent.CROSSING_BE.get(), CrossingRenderer::new);
        event.registerBlockEntityRenderer(SamidareContent.ROAD_SIGNAL_BE.get(), RoadSignalRenderer::new);
        event.registerEntityRenderer(SamidareContent.ROLLER_CARGO.get(), RollerCargoRenderer::new);
        event.registerEntityRenderer(SamidareContent.FURNITURE_SEAT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerBlockEntityRenderer(SamidareContent.BOARD_BE.get(), BoardRenderer::new);
        event.registerBlockEntityRenderer(SamidareContent.TRUENO_BE.get(), TruenoRenderer::new);
        event.registerBlockEntityRenderer(SamidareContent.WRITABLE_SIGN_BE.get(), WritableSignRenderer::new);
        event.registerBlockEntityRenderer(SamidareContent.DIRECTION_BOARD_BE.get(), DirectionBoardRenderer::new);
        event.registerBlockEntityRenderer(SamidareContent.SCREEN_BE.get(), ScreenRenderer::new);
        event.registerBlockEntityRenderer(SamidareContent.AUTO_DOOR_BE.get(), AutoDoorRenderer::new);
        event.registerBlockEntityRenderer(SamidareContent.PARKING_GATE_BE.get(), ParkingGateRenderer::new);
        event.registerBlockEntityRenderer(SamidareContent.CITY_FIXTURE_BE.get(), CityFixtureRenderer::new);
        event.registerBlockEntityRenderer(com.l1ght.samidare.registry.ShrineContent.EMA_WALL_BE.get(), EmaWallRenderer::new);
        event.registerBlockEntityRenderer(com.l1ght.samidare.music.MusicPlayers.deckType.get(),
                com.l1ght.samidare.client.music.TurntableRenderer::new);
    }

    @SubscribeEvent
    public static void cityGeometry(ModelEvent.RegisterLoaders event) {
        event.register(com.l1ght.samidare.city.CityFixtures.id("city_fixture"), CityFixtureModel.LOADER);
        event.register(com.l1ght.samidare.city.CityFixtures.id("urban_part"), UrbanModel.LOADER);
        event.register(com.l1ght.samidare.city.CityFixtures.id("park_entrance"), ParkEntranceModel.LOADER);
    }

    @SubscribeEvent
    public static void additionalModels(ModelEvent.RegisterStandalone event) {
        com.l1ght.samidare.client.model.SceneBake261.register(event, SamidareClient::catalog);
    }
    private static void catalog(com.l1ght.samidare.client.model.SceneBake261.Register event) {
        com.l1ght.samidare.client.terminal.TerminalClient.models(event);
        TruenoRenderer.register(event);
        CityFixtureModel.beginReload();
        UrbanModel.beginReload();
        for (var spec : com.l1ght.samidare.city.CityFixtures.ALL) {
            if (spec.needsEntity()) event.register(CityFixtureModel.resource(spec.id()));
        }
        JoineryModel.register(event);
        TabletopModel.register(event);
        AeroGlassModel.registerModels(event);
        GroundLitterModel.registerModels(event);
        FanRenderer.registerModels(event);
        TatamiModel.register(event);
        HomeRenderer.models(event);
        EmaWallRenderer.registerModels(event);
        com.l1ght.samidare.client.music.TurntableRenderer.registerModels(event);
        event.register(CrossingRenderer.ARM);
        event.register(CrossingRenderer.ARM_ROOT);
        event.register(CrossingRenderer.ARM_TIP);
        event.register(ParkingGateRenderer.ARM);
        event.register(ParkingGateRenderer.ARM_ROOT);
        event.register(ParkingGateRenderer.ARM_TIP);
        event.register(CrossingRenderer.LAMP0);
        event.register(CrossingRenderer.LAMP1);
        for (var model : RoadSignalRenderer.MODELS) event.register(model);
        for (var leaves : AutoDoorRenderer.LEAVES) {
            for (var model : leaves) event.register(model);
        }
        for (var panels : AutoDoorRenderer.RESIDENTIAL) {
            for (var column : panels) {
                for (var model : column) event.register(model);
            }
        }
    }

    @SubscribeEvent
    public static void movingModels(ModelEvent.BakingCompleted event) {
        com.l1ght.samidare.client.model.SceneBake261.apply(event);
        CityFixtureModel.completeReload(event);
        RollerMotion.clear();
        EscalatorMotion.clear();
    }

    @SubscribeEvent
    public static void cullingCompatibility(net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent event) {
        event.enqueueWork(FixtureVisibility::install);
    }

    @SubscribeEvent
    public static void trainColors(RegisterColorHandlersEvent.BlockTintSources event) {
        ShinkansenLighting.register(event);
    }

    @SubscribeEvent
    public static void floorModels(ModelEvent.ModifyBakingResult event) {
        com.l1ght.samidare.client.model.SceneBake261.decorate(event, SamidareClient::decorate);
    }
    private static void decorate(com.l1ght.samidare.client.model.SceneBake261.Bake event) {
        com.l1ght.samidare.client.terminal.TerminalClient.laptopModel(event);
        AeroGlassModel.wrap(event);
        GroundLitterModel.wrap(event);
        GardenPlantModel.wrap(event);
        TatamiModel.wrap(event);
        NameplateMountModel.wrap(event);
        com.l1ght.samidare.client.sra.StructuralDetail.wrap(event);
        RoofWallModel.wrap(event);
        TreeCutModel.wrap(event);
        ReflectedAssemblyModel.wrap(event);
        JoineryModel.wrap(event);
        TabletopModel.wrap(event);
        CourtSurfaceModel.wrap(event);
        var samples = new FloorBakedModel.Samples();
        Map<String, FloorBakedModel.Tiles> materials = new HashMap<>();
        for (String[] material : FloorMaterials.ALL) {
            TextureAtlasSprite[] sprites = new TextureAtlasSprite[3];
            for (int variant = 0; variant < sprites.length; variant++) {
                var name = Identifier.fromNamespaceAndPath(Samidare.MOD_ID,
                        "block/floor/" + FloorMaterials.texture(material[0]) + "_v" + variant);
                sprites[variant] = event.getTextureGetter().apply(name);
            }
            var tiles = new FloorBakedModel.Tiles(sprites, samples);
            for (String shape : FloorMaterials.SHAPES) materials.put(material[0] + shape, tiles);
        }
        event.getModels().replaceAll((id, model) -> {
            String path = id.id().getPath();
            if (path.startsWith("block/")) path = path.substring("block/".length());
            var tiles = id.id().getNamespace().equals(Samidare.MOD_ID) ? materials.get(path) : null;
            return tiles == null ? model : new FloorBakedModel(model, tiles, id.variant().equals("inventory"));
        });
    }

    private SamidareClient() {}
}
