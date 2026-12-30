package com.l1ght.samidare.client;

import com.l1ght.samidare.client.model.*;
import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.BasinWater;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.registry.FloorMaterials;
import com.l1ght.samidare.registry.SamidareContent;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

import com.l1ght.samidare.client.terminal.TerminalClient;
import com.l1ght.samidare.client.music.MusicClient;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.event.client.player.ClientPickBlockGatherCallback;
import net.fabricmc.fabric.api.resource.*;
import net.minecraft.server.packs.PackType;

public final class SamidareClient implements net.fabricmc.api.ClientModInitializer {
    @Override public void onInitializeClient() {
        registerRenderers();
        ClientChunkEvents.CHUNK_LOAD.register(ApartmentFinish::boundary);
        ClientChunkEvents.CHUNK_UNLOAD.register(ApartmentFinish::boundary);
        ClientChunkEvents.CHUNK_UNLOAD.register(RollerMotion::drop);
        ClientChunkEvents.CHUNK_UNLOAD.register(EscalatorMotion::drop);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            ApartmentFinish.tick();
            RollerMotion.tick();
            EscalatorMotion.tick();
        });
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(RollerMotion::draw);
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(EscalatorMotion::draw);
        HudRenderCallback.EVENT.register((gui, time) -> VendingHint.price(gui));
        com.l1ght.samidare.client.settings.SamidareConfigScreen.register();
        PlacementPreview.keys();
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> FixtureVisibility.install());
        ClientChunkEvents.CHUNK_UNLOAD.register(com.l1ght.samidare.client.sra.SectionLod::drop);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            com.l1ght.samidare.client.sra.SectionLod.leave(); PlacementPreview.clear(); CourtClient.leave(); DrawingAtlas.leave();
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            com.l1ght.samidare.client.sra.SectionLod.tick(); PlacementPreview.tick(); TabletopClient.release(); CourtClient.tick();
        });
        WorldRenderEvents.LAST.register(PlacementPreview::render);
        WorldRenderEvents.LAST.register(CourtClient::render);
        HudRenderCallback.EVENT.register((gui, time) -> CourtClient.hud(gui));
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register(TabletopClient::outline);
        itemProperties();
        MusicClient.install();
        TerminalClient.property();
        TerminalClient.register();
        ShinkansenLighting.register();
        FluidRenderHandlerRegistry.INSTANCE.register(BasinWater.WATER.get(), new BasinWaterRenderer());
        BlockRenderLayerMap.INSTANCE.putFluid(BasinWater.WATER.get(), RenderType.translucent());
        SceneModelResolver.register();
        ModelLoadingPlugin.register(context -> {
            ModelEvent.RegisterAdditional add = id -> context.addModels(id.id());
            additionalModels(add);
            TerminalClient.models(add);
            MimicWallCompat.register(context);
        });
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override public ResourceLocation getFabricId() { return ResourceLocation.fromNamespaceAndPath("samidare", "client_textures"); }
            @Override public void onResourceManagerReload(net.minecraft.server.packs.resources.ResourceManager resources) {
                BoardLayout.clear(); DrawingAtlas.clear(); BoardFonts.reload(resources);
                SignGlyphs.reload(resources);
                StationSignTexture.reload(resources);
                com.l1ght.samidare.client.music.TurntableRenderer.clearLabels();
            }
        });
        ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof com.l1ght.samidare.platform.LoadAware aware) aware.onLoad();
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> { MusicClient.tick(); TerminalClient.tick(); });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> TerminalClient.login());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { MusicClient.logout(); TerminalClient.logout(); });
        ItemTooltipCallback.EVENT.register((stack, context, flags, lines) -> BlockTooltips.tooltip(stack, lines,flags.isAdvanced()));
        WorldRenderEvents.LAST.register(TerminalClient::worldScreen);
        HudRenderCallback.EVENT.register((gui, time) -> TerminalClient.guideHint(gui));
        ClientPickBlockGatherCallback.EVENT.register((player, hit) -> {
            if (hit instanceof net.minecraft.world.phys.BlockHitResult blockHit) {
                var pos = blockHit.getBlockPos();
                var state = player.level().getBlockState(pos);
                if (com.l1ght.samidare.block.BicycleRack.handles(state))
                    return com.l1ght.samidare.block.BicycleRack.pickBike(player.level(),pos,hit.getLocation());
                if (state.getBlock() instanceof com.l1ght.samidare.urban.UrbanBlock part)
                    return part.pickPart(state, hit, player.level(), pos, player);
            }
            return net.minecraft.world.item.ItemStack.EMPTY;
        });
    }

    public static void itemProperties() {
        ItemProperties.register(SamidareContent.ITEMS_BY_ID.get("konbini_shelf").get(),
                SamidareContent.SHELF_GOODS, (stack, level, entity, seed) -> {
                    Props.Goods goods = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(Props.GOODS);
                    return goods == null ? Props.Goods.DRINKS.ordinal() : goods.ordinal();
                });
    }

    public static void registerRenderers() {
        BlockEntityRendererRegistry.register(SamidareContent.HOME_BE.get(), HomeRenderer::new);
        BlockEntityRendererRegistry.register(SamidareContent.FAN_BE.get(), FanRenderer::new);
        BlockEntityRendererRegistry.register(SamidareContent.CROSSING_BE.get(), CrossingRenderer::new);
        BlockEntityRendererRegistry.register(SamidareContent.ROAD_SIGNAL_BE.get(), RoadSignalRenderer::new);
        EntityRendererRegistry.register(SamidareContent.ROLLER_CARGO.get(), RollerCargoRenderer::new);
        EntityRendererRegistry.register(SamidareContent.FURNITURE_SEAT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        BlockEntityRendererRegistry.register(SamidareContent.BOARD_BE.get(), BoardRenderer::new);
        BlockEntityRendererRegistry.register(SamidareContent.TRUENO_BE.get(), TruenoRenderer::new);
        BlockEntityRendererRegistry.register(SamidareContent.WRITABLE_SIGN_BE.get(), WritableSignRenderer::new);
        BlockEntityRendererRegistry.register(SamidareContent.DIRECTION_BOARD_BE.get(), DirectionBoardRenderer::new);
        BlockEntityRendererRegistry.register(SamidareContent.SCREEN_BE.get(), ScreenRenderer::new);
        BlockEntityRendererRegistry.register(SamidareContent.AUTO_DOOR_BE.get(), AutoDoorRenderer::new);
        BlockEntityRendererRegistry.register(SamidareContent.PARKING_GATE_BE.get(), ParkingGateRenderer::new);
        BlockEntityRendererRegistry.register(SamidareContent.CITY_FIXTURE_BE.get(), CityFixtureRenderer::new);
        BlockEntityRendererRegistry.register(com.l1ght.samidare.registry.ShrineContent.EMA_WALL_BE.get(), EmaWallRenderer::new);
        BlockEntityRendererRegistry.register(com.l1ght.samidare.music.MusicPlayers.deckType.get(),
                com.l1ght.samidare.client.music.TurntableRenderer::new);
    }

    public static void additionalModels(ModelEvent.RegisterAdditional event) {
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

    public static void clearCityLevel() {
        ApartmentFinish.reload();
        RollerMotion.clear();
        EscalatorMotion.clear();
    }

    public static void movingModels(net.minecraft.client.resources.model.ModelManager manager) {
        CityFixtureModel.completeReload(manager);
        RollerMotion.clear();
        EscalatorMotion.clear();
        PlacementPreview.clear();
    }

    public static void floorModels(ModelEvent.ModifyBakingResult event) {
        TerminalClient.laptopModel(event);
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
                var name = ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID,
                        "block/floor/" + FloorMaterials.texture(material[0]) + "_v" + variant);
                sprites[variant] = event.getTextureGetter().apply(new Material(TextureAtlas.LOCATION_BLOCKS, name));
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

    public SamidareClient() {}
}
