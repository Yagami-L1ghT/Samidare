package com.l1ght.samidare;

import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.board.BoardPackets;
import com.l1ght.samidare.data.SamidareData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

@Mod(Samidare.MOD_ID)
public final class Samidare {
    public static final String MOD_ID = "samidare";

    public Samidare(IEventBus modBus, ModContainer container) {
        SamidareContent.register(modBus);
        com.l1ght.samidare.tabletop.SurfaceStore.register(modBus);
        com.l1ght.samidare.court.CourtStore.register(modBus);
        com.l1ght.samidare.music.MusicSettings.register(container);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.l1ght.samidare.block.MultiBlock::allowPruning);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.l1ght.samidare.terminal.TerminalSettings::load);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.l1ght.samidare.terminal.TerminalSettings::unload);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.l1ght.samidare.terminal.TerminalSettings::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.l1ght.samidare.terminal.TerminalPolicy::permissionChanged);
        modBus.addListener(com.l1ght.samidare.terminal.TerminalPolicy::register);
        modBus.addListener(com.l1ght.samidare.terminal.TerminalNetwork::register);
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            com.l1ght.samidare.client.settings.SamidareConfigScreen.register(container);
        }
        com.l1ght.samidare.block.BasinWater.register(modBus);
        modBus.addListener(com.l1ght.samidare.placement.PlacementTurn::register);
        modBus.addListener(BoardPackets::register);
        modBus.addListener(com.l1ght.samidare.board.SignTextPackets::register);
        modBus.addListener(com.l1ght.samidare.board.DirectionBoardPackets::register);
        modBus.addListener(com.l1ght.samidare.screen.ScreenPackets::register);
        modBus.addListener(com.l1ght.samidare.city.CityFixturePackets::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) ->
                com.l1ght.samidare.screen.ScreenPackets.forget(event.getEntity().getUUID()));
        modBus.addListener(SamidareData::gather);
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) -> {
            var blocks = SamidareContent.BLOCKS.getEntries().stream().map(e -> e.get())
                    .sorted((a, b) -> b.getStateDefinition().getPossibleStates().size() - a.getStateDefinition().getPossibleStates().size()).toList();
            var log = com.mojang.logging.LogUtils.getLogger();
            log.info("Samidare states: {} blocks, {} total", blocks.size(), blocks.stream().mapToInt(b -> b.getStateDefinition().getPossibleStates().size()).sum());
            blocks.stream().limit(20).forEach(b -> log.info("  {} {}", b.getStateDefinition().getPossibleStates().size(),
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b)));
        });
        if (net.neoforged.fml.ModList.get().isLoaded("create")) com.l1ght.samidare.compat.create.CreateCompat.init(modBus);
    }
}
