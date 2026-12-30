package com.l1ght.samidare;

import com.l1ght.samidare.block.*;
import com.l1ght.samidare.block.konbini.AutoDoorBlock;
import com.l1ght.samidare.city.CityFixtureEvents;
import com.l1ght.samidare.music.MusicSettings;
import com.l1ght.samidare.platform.Messages;
import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.screen.ScreenBlock;
import com.l1ght.samidare.screen.ScreenPackets;
import com.l1ght.samidare.terminal.TerminalSettings;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

public final class Samidare implements ModInitializer {
    public static final String MOD_ID = "samidare";

    @Override
    public void onInitialize() {
        BasinWater.register();
        SamidareContent.register();
        CityFixtureEvents.register();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof com.l1ght.samidare.platform.LoadAware aware) aware.onLoad();
        });
        net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) ->
                com.l1ght.samidare.block.BicycleRack.allowBreak(level,pos,state,player)
                        && (!(state.getBlock() instanceof com.l1ght.samidare.urban.UrbanBlock block)
                        || block.allowBreak(state, level, pos, player, player.hasCorrectToolForDrops(state))));
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.COPY_FROM.register((from, to, alive) -> {
            if (alive) ((com.l1ght.samidare.platform.PlayerGuide) to).samidare$guideData()
                    .merge(((com.l1ght.samidare.platform.PlayerGuide) from).samidare$guideData());
        });
        UseBlockCallback.EVENT.register(MultiBlock::sneakUse);
        var last=net.minecraft.resources.Identifier.fromNamespaceAndPath("samidare","tabletop");
        UseBlockCallback.EVENT.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE,last);
        UseBlockCallback.EVENT.register(last,com.l1ght.samidare.tabletop.SurfaceActions::place);
        UseBlockCallback.EVENT.register(last,com.l1ght.samidare.tabletop.TrayMove::confirm);
        UseBlockCallback.EVENT.register(last,com.l1ght.samidare.home.HomeLinks::pair);
        ServerTickEvents.END_SERVER_TICK.register(TerminalSettings::tick);
        ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(com.l1ght.samidare.school.SchoolActions::motion));
        ServerChunkEvents.CHUNK_LOAD.register((world,chunk,generated) -> PanelChunkRefresh.load(world,chunk));
        net.fabricmc.fabric.api.event.player.PlayerPickItemEvents.BLOCK.register((player,pos,state,includeData) -> {
            if (com.l1ght.samidare.block.BicycleRack.handles(state)) {
                var ray = player.pick(player.blockInteractionRange(),1f,false);
                if (ray instanceof net.minecraft.world.phys.BlockHitResult target && target.getBlockPos().equals(pos))
                    return com.l1ght.samidare.block.BicycleRack.pickBike(player.level(),pos,target.getLocation());
            }
            if (state.getBlock() instanceof com.l1ght.samidare.urban.UrbanBlock part) {
                var hit = player.pick(player.blockInteractionRange(),1f,false);
                if (hit instanceof net.minecraft.world.phys.BlockHitResult block && block.getBlockPos().equals(pos))
                    return part.pickPart(state,hit,player.level(),pos,player);
            }
            return net.minecraft.world.item.ItemStack.EMPTY;
        });
        ServerChunkEvents.CHUNK_UNLOAD.register(PanelChunkRefresh::unload);
        ServerTickEvents.END_LEVEL_TICK.register(PanelChunkRefresh::flush);
        ServerChunkEvents.CHUNK_UNLOAD.register(AutoDoorBlock::unload);
        ServerTickEvents.END_LEVEL_TICK.register(MultiBlockCleanup::retryLoadedChunks);
        ServerTickEvents.END_LEVEL_TICK.register(ScreenBlock::processLayouts);
        ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(AutoDoorBlock::detectPlayers));
        ServerLifecycleEvents.SERVER_STARTING.register(TerminalSettings::load);
        ServerLifecycleEvents.SERVER_STOPPED.register(TerminalSettings::unload);
        ServerLifecycleEvents.SERVER_STARTING.register(MusicSettings::load);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ScreenPackets.forget(handler.player.getUUID()));
        var bus = new Messages();
        com.l1ght.samidare.board.BoardPackets.register(bus);
        com.l1ght.samidare.board.SignTextPackets.register(bus);
        com.l1ght.samidare.board.DirectionBoardPackets.register(bus);
        ScreenPackets.register(bus);
        com.l1ght.samidare.city.CityFixturePackets.register(bus);
        com.l1ght.samidare.shrine.ShrinePackets.register(bus);
        com.l1ght.samidare.terminal.TerminalNetwork.register(bus);
        com.l1ght.samidare.tabletop.SurfacePackets.register(bus);
        com.l1ght.samidare.court.CourtPackets.register(bus);
        com.l1ght.samidare.placement.PlacementTurn.register(bus);
        com.l1ght.samidare.terminal.TerminalPolicy.register(bus);
        MusicSettings.register(bus);
        var blocks = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        var registered = blocks.stream().filter(b -> MOD_ID.equals(blocks.getKey(b).getNamespace())).toList();
        com.mojang.logging.LogUtils.getLogger().info("Samidare states: {} blocks, {} total", registered.size(),
                registered.stream().mapToInt(b -> b.getStateDefinition().getPossibleStates().size()).sum());
    }
}
