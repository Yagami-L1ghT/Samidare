package com.l1ght.samidare.block;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.konbini.FasciaBlock;
import com.l1ght.samidare.board.DirectionBoardBlock;
import com.l1ght.samidare.city.CityFixtureBlock;
import com.l1ght.samidare.compat.create.CreateCompat;
import com.l1ght.samidare.shrine.ShrineBoundaryBlock;
import com.l1ght.samidare.shrine.ShrineRopeBlock;
import com.l1ght.samidare.shrine.ShrineRitualBlock;
import com.l1ght.samidare.urban.StreetBlock;
import com.l1ght.samidare.urban.UrbanBlock;
import java.util.BitSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkEvent;

@EventBusSubscriber(modid = Samidare.MOD_ID)
public final class PanelChunkRefresh {
    @SubscribeEvent
    public static void load(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        var server = level.getServer();
        server.tell(new net.minecraft.server.TickTask(server.getTickCount(), () -> refresh(level, chunk)));
    }

    private static void refresh(ServerLevel level, LevelChunk chunk) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        if (level.getChunkSource().getChunkNow(chunk.getPos().x, chunk.getPos().z) != chunk) return;
        MultiBlockCleanup.reconcile(level, chunk.getPos());
        refreshUrbanSkylight(level, chunk, x0, z0);
        if (ModList.get().isLoaded("create")) CreateCompat.refreshBogeyStyles(level, chunk);
        var pos = new BlockPos.MutableBlockPos();
        var sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            var section = sections[index];
            if (!section.maybeHas(PanelChunkRefresh::needsRefresh)) continue;
            int y0 = level.getSectionYFromSectionIndex(index) * 16;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        if (!needsRefresh(section.getBlockState(x, y, z))) continue;
                        refreshAt(level, pos.set(x0 + x, y0 + y, z0 + z));
                    }
                }
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos start = new BlockPos(x0 + (side == Direction.EAST ? 15 : 0), 0,
                    z0 + (side == Direction.SOUTH ? 15 : 0)).relative(side);
            LevelChunk neighbor = level.getChunkSource().getChunkNow(start.getX() >> 4, start.getZ() >> 4);
            if (neighbor == null) continue;
            for (int index = 0; index < sections.length; index++) {
                var section = neighbor.getSections()[index];
                if (!section.maybeHas(PanelChunkRefresh::needsNeighborRefresh)) continue;
                int y0 = level.getSectionYFromSectionIndex(index) * 16;
                for (int y = 0; y < 16; y++) {
                    for (int i = 0; i < 16; i++) {
                        refreshAt(level, pos.set(start.getX() + (side.getAxis() == Direction.Axis.Z ? i : 0),
                                y0 + y, start.getZ() + (side.getAxis() == Direction.Axis.X ? i : 0)));
                    }
                }
            }
        }
    }

    private static void refreshUrbanSkylight(ServerLevel level, LevelChunk chunk, int x0, int z0) {
        if (!level.dimensionType().hasSkyLight()) return;
        var columns = new BitSet(256);
        for (BlockPos pos : chunk.getBlockEntitiesPos()) {
            if (chunk.getBlockState(pos).getBlock() instanceof UrbanBlock) {
                columns.set((pos.getZ() & 15) * 16 + (pos.getX() & 15));
            }
        }
        if (columns.isEmpty()) return;

        // Undo stale light columns already saved with the old full-cube fallback.
        chunk.initializeLightSources();
        var sources = chunk.getSkyLightSources();
        var light = level.getChunkSource().getLightEngine();
        for (int column = columns.nextSetBit(0); column >= 0; column = columns.nextSetBit(column + 1)) {
            int x = column & 15, z = column >> 4;
            int y = Math.max(level.getMinBuildHeight(), sources.getLowestSourceY(x, z));
            if (y >= level.getMaxBuildHeight()) continue;
            var pos = new BlockPos(x0 + x, y, z0 + z);
            if (level.getBrightness(LightLayer.SKY, pos) < 15
                    || (y > level.getMinBuildHeight() && level.getBrightness(LightLayer.SKY, pos.below()) == 15)) {
                light.checkBlock(pos);
            }
        }
    }

    private static boolean needsNeighborRefresh(BlockState state) {
        return state.getBlock() instanceof ConnectedPanelBlock || state.getBlock() instanceof MeshPostBlock
                || state.getBlock() instanceof MeshTransitionPostBlock
                || state.getBlock() instanceof AuroraPaneBlock || state.getBlock() instanceof OfficeDeskBlock || RailBogeyBlock.needsFloor(state)
                || state.getBlock() instanceof DirectionBoardBlock
                || state.getBlock() instanceof ShrineRopeBlock || state.getBlock() instanceof ShrineRitualBlock.FortuneRack
                || StreetBlock.isAccessConnector(state)
                || state.getBlock() instanceof ShrineBoundaryBlock || state.getBlock() instanceof EdgeLineBlock
                || state.getBlock() instanceof StreetBlock wall && wall.connectsGardenWall();
    }

    private static boolean needsRefresh(BlockState state) {
        return needsNeighborRefresh(state) || state.getBlock() instanceof FasciaBlock || state.getBlock() instanceof AeroJellyGlassBlock
                || state.getBlock() instanceof CityFixtureBlock fixture && fixture.isVacantMember(state)
                || state.getBlock() instanceof StreetBlock signal && signal.cyclesSignal();
    }

    static void refreshPlacement(ServerLevel level, java.util.List<BlockPos> positions) {
        for (BlockPos pos : positions) refreshPlacement(level, pos);
    }

    static void refreshPlacement(ServerLevel level, BlockPos pos) {
        refreshAt(level, pos);
        for (Direction side : Direction.values()) {
            BlockPos adjacent = pos.relative(side);
            if (level.hasChunkAt(adjacent)) refreshAt(level, adjacent);
        }
    }

    private static void refreshAt(ServerLevel level, BlockPos pos) {
        BlockState before = level.getBlockState(pos), after = before;
        if (before.getBlock() instanceof StreetBlock signal && signal.cyclesSignal()) {
            signal.refreshSignal(level, pos, before);
        } else if (before.getBlock() instanceof CityFixtureBlock fixture && fixture.isVacantMember(before)) {
            level.removeBlock(pos.immutable(), false);
        } else if (before.getBlock() instanceof ShrineBoundaryBlock wall) {
            after = wall.connect(before, level, pos);
        } else if (before.getBlock() instanceof ShrineRopeBlock rope) {
            after = rope.connect(before, level, pos);
        } else if (before.getBlock() instanceof ShrineRitualBlock.FortuneRack rack) {
            after = rack.connect(before, level, pos);
        } else if (before.getBlock() instanceof DirectionBoardBlock board) {
            board.refreshAssembly(level, pos, before);
        } else if (before.getBlock() instanceof ConnectedPanelBlock panel) {
            after = panel.connect(before, level, pos);
        } else if (before.getBlock() instanceof MeshTransitionPostBlock post) {
            after = post.connect(before, level, pos);
        } else if (before.getBlock() instanceof EdgeLineBlock edge) {
            after = edge.joinedState(before, level, pos);
        } else if (before.getBlock() instanceof OfficeDeskBlock desk) {
            after = desk.connect(before, level, pos);
        } else if (before.getBlock() instanceof StreetBlock wall && wall.connectsGardenWall()) {
            after = wall.connect(before, level, pos);
        } else if (StreetBlock.isAccessConnector(before) && before.getBlock() instanceof StreetBlock access) {
            after = access.connect(before, level, pos);
        } else if (before.getBlock() instanceof FasciaBlock fascia) {
            after = fascia.connect(before, level, pos);
        } else if (before.getBlock() instanceof AeroJellyGlassBlock glass) {
            after = glass.refreshStack(level, pos, before);
        } else if (before.getBlock() instanceof AuroraPaneBlock pane) {
            after = pane.refreshConnections(before, level, pos);
        } else if (before.getBlock() instanceof MeshPostBlock post) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos neighbor = pos.relative(side);
                if (level.hasChunkAt(neighbor)) after = post.connect(after, side, level.getBlockState(neighbor));
            }
        } else if (RailBogeyBlock.needsFloor(before)) {
            after = RailBogeyBlock.matchCarFloor(before, level, pos);
        }
        if (after != before) level.setBlock(pos.immutable(), after, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private PanelChunkRefresh() {}
}
