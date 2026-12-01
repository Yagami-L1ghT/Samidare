package com.l1ght.samidare.block;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.konbini.FasciaBlock;
import com.l1ght.samidare.compat.create.CreateCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;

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

    private static boolean needsNeighborRefresh(BlockState state) {
        return state.getBlock() instanceof ConnectedPanelBlock || state.getBlock() instanceof MeshPostBlock
                || state.getBlock() instanceof AuroraPaneBlock || RailBogeyBlock.needsFloor(state);
    }

    private static boolean needsRefresh(BlockState state) {
        return needsNeighborRefresh(state) || state.getBlock() instanceof FasciaBlock || state.getBlock() instanceof AeroJellyGlassBlock;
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
        if (before.getBlock() instanceof ConnectedPanelBlock panel) {
            after = panel.connect(before, level, pos);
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
