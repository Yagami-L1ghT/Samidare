package com.l1ght.samidare.block;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.konbini.FasciaBlock;
import com.l1ght.samidare.board.DirectionBoardBlock;
import com.l1ght.samidare.city.CityFixtureBlock;
import com.l1ght.samidare.compat.create.CreateCompat;
import com.l1ght.samidare.school.SchoolBlock;
import com.l1ght.samidare.shrine.ShrineBoundaryBlock;
import com.l1ght.samidare.shrine.ShrineRopeBlock;
import com.l1ght.samidare.shrine.ShrineRitualBlock;
import com.l1ght.samidare.urban.StreetBlock;
import com.l1ght.samidare.urban.UrbanBlock;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import java.lang.ref.WeakReference;
import java.util.BitSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.TickEvent.LevelTickEvent;

@EventBusSubscriber(modid = Samidare.MOD_ID)
public final class PanelChunkRefresh {
    public interface Owner { PanelChunkRefresh samidare$panels(); }

    public static PanelChunkRefresh of(ServerLevel level) { return ((Owner) level).samidare$panels(); }

    // Per dimension, server thread only. No strong chunk references or saved data. An
    // empty set marks a published chunk without allocating a collection for it.
    private final Long2ObjectLinkedOpenHashMap<WeakReference<LevelChunk>> pending = new Long2ObjectLinkedOpenHashMap<>();
    private final Long2ObjectOpenHashMap<LongSet> ready = new Long2ObjectOpenHashMap<>();
    private int landingCount;

    // Soft limit per dimension. Preserve FIFO order, process at least one entry,
    // and never suspend a published chunk halfway through its reconciliation.
    private static final int MAX_ATTEMPTS = 64;
    private static final long REFRESH_NANOS = 2_000_000L;

    @SubscribeEvent
    public static void load(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        // Even getChunkNow may expose NeoForge's currentlyLoading chunk inside Load.
        // Publish only at the end of a level tick, after the callback has unwound.
        var panels = of(level);
        long key = chunk.getPos().toLong();
        panels.forget(key);
        panels.pending.put(key, new WeakReference<>(chunk));
    }

    @SubscribeEvent
    public static void unload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        of(level).forget(chunk.getPos().toLong());
    }

    private void forget(long key) {
        pending.remove(key);
        var removed = ready.remove(key);
        if (removed != null) landingCount -= removed.size();
    }

    @SubscribeEvent
    public static void flush(LevelTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        if (!(event.level instanceof ServerLevel level)) return;
        var panels = of(level);
        var queue = panels.pending;
        if (queue.isEmpty()) return;
        int budget = Math.min(MAX_ATTEMPTS, queue.size());
        long start = System.nanoTime();
        for (int i = 0; i < budget && !queue.isEmpty(); i++) {
            if (i != 0 && System.nanoTime() - start >= REFRESH_NANOS) break;
            long key = queue.firstLongKey();
            var ref = queue.removeFirst();
            var chunk = ref.get();
            if (chunk == null) continue;
            var published = level.getChunkSource().getChunkNow(chunk.getPos().x, chunk.getPos().z);
            if (published == null) queue.put(key, ref);
            else if (published == chunk) {
                panels.ready.put(key, LongSets.EMPTY_SET);
                panels.refresh(level, chunk);
            }
        }
    }

    public LevelChunk readyChunk(ServerLevel level, BlockPos pos) {
        int x = pos.getX() >> 4, z = pos.getZ() >> 4;
        return ready.containsKey(ChunkPos.asLong(x, z)) ? level.getChunkSource().getChunkNow(x, z) : null;
    }

    public void landing(BlockPos pos, boolean present) {
        long key = ChunkPos.asLong(pos);
        var set = ready.get(key);
        if (set == null) return; // The load pass will see the final state.
        if (present) {
            if (set.isEmpty()) ready.put(key, set = new LongOpenHashSet());
            if (set.add(pos.asLong())) landingCount++;
        } else if (!set.isEmpty() && set.remove(pos.asLong())) {
            landingCount--;
            if (set.isEmpty()) ready.put(key, LongSets.EMPTY_SET);
        }
    }

    // A doorway or its supporting floor can affect only an adjacent landing at
    // most one block higher/lower. Reject unrelated edits without a world read.
    public boolean nearLanding(BlockPos pos) {
        if (landingCount == 0) return false;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        var local = ready.get(ChunkPos.asLong(pos));
        if (local == null) return false;
        if (local.isEmpty() && (x & 15) != 0 && (x & 15) != 15 && (z & 15) != 0 && (z & 15) != 15) return false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int nx = x + side.getStepX(), nz = z + side.getStepZ();
            var set = (x >> 4) == (nx >> 4) && (z >> 4) == (nz >> 4) ? local : ready.get(ChunkPos.asLong(nx >> 4, nz >> 4));
            if (set == null || set.isEmpty()) continue;
            for (int dy = -1; dy <= 1; dy++) if (set.contains(BlockPos.asLong(nx, y + dy, nz))) return true;
        }
        return false;
    }

    private void refresh(ServerLevel level, LevelChunk chunk) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        MultiBlockCleanup.reconcile(level, chunk.getPos());
        refreshUrbanSkylight(level, chunk, x0, z0);
        if (ModList.get().isLoaded("create")) CreateCompat.refreshBogeyStyles(level, chunk);
        var pos = new BlockPos.MutableBlockPos();
        var local = new Conn.Local(chunk);
        var sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            var section = sections[index];
            if (section.hasOnlyAir() || !section.maybeHas(PanelChunkRefresh::needsRefresh)) continue;
            int y0 = level.getSectionYFromSectionIndex(index) * 16;
            // The palette test admits whole sections. Most cells in them are air
            // or repeated wall/floor states. Reuse only the pure classification,
            // never the world-dependent join, signal tick or lookup result.
            BlockState last = null;
            boolean eligible = false;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        var state = section.getBlockState(x, y, z);
                        if (state.isAir()) continue;
                        if (state != last) {
                            last = state;
                            eligible = needsRefresh(state);
                        }
                        if (eligible) refreshAt(level, pos.set(x0 + x, y0 + y, z0 + z), state, local);
                    }
                }
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos start = new BlockPos(x0 + (side == Direction.EAST ? 15 : 0), 0,
                    z0 + (side == Direction.SOUTH ? 15 : 0)).relative(side);
            LevelChunk neighbor = readyChunk(level, start);
            if (neighbor == null) continue;
            var border = new Conn.Local(neighbor);
            boolean alongX = side.getAxis() == Direction.Axis.Z;
            for (int index = 0; index < sections.length; index++) {
                var section = neighbor.getSections()[index];
                if (section.hasOnlyAir() || !section.maybeHas(PanelChunkRefresh::needsNeighborRefresh)) continue;
                int y0 = level.getSectionYFromSectionIndex(index) * 16;
                for (int y = 0; y < 16; y++) {
                    for (int i = 0; i < 16; i++) {
                        int x = start.getX() + (alongX ? i : 0), z = start.getZ() + (alongX ? 0 : i);
                        var state = section.getBlockState(x & 15, y, z & 15);
                        // A palette hit anywhere in this section is not a reason to run
                        // unrelated fixtures, timers or cleanup on the entire border.
                        if (needsNeighborRefresh(state)) refreshAt(level, pos.set(x, y0 + y, z), state, border);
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
                || state.getBlock() instanceof SchoolBlock school && school.needsJoinRefresh(state)
                || state.getBlock() instanceof DirectionBoardBlock
                || state.getBlock() instanceof ShrineRopeBlock || state.getBlock() instanceof ShrineRitualBlock.FortuneRack
                || StreetBlock.isAccessConnector(state)
                || state.getBlock() instanceof ShrineBoundaryBlock || state.getBlock() instanceof EdgeLineBlock
                || state.getBlock() instanceof StreetBlock wall && wall.connectsGardenWall();
    }

    private static boolean needsRefresh(BlockState state) {
        return needsNeighborRefresh(state) || state.getBlock() instanceof FasciaBlock || state.getBlock() instanceof AeroJellyGlassBlock
                || state.getBlock() instanceof CityFixtureBlock fixture && fixture.isVacantMember(state)
                || (state.getBlock() instanceof CityFixtureBlock || state.getBlock() instanceof SchoolBlock)
                    && state.getLightEmission() > 0
                || state.getBlock() instanceof StreetBlock signal && signal.cyclesSignal();
    }

    static void refreshPlacement(ServerLevel level, java.util.List<BlockPos> positions) {
        for (BlockPos pos : positions) refreshPlacement(level, pos);
    }

    static void refreshPlacement(ServerLevel level, BlockPos pos) {
        refreshAt(level, pos);
        for (Direction side : Direction.values()) {
            BlockPos adjacent = pos.relative(side);
            refreshAt(level, adjacent);
        }
    }

    private static void refreshAt(ServerLevel level, BlockPos pos) {
        var current = Conn.peek(level, pos);
        if (current != null) refreshAt(level, pos, current, null);
    }

    private static void refreshAt(ServerLevel level, BlockPos pos, BlockState before, Conn.Local local) {
        BlockState after = before;
        if (before.getBlock() instanceof StreetBlock signal && signal.cyclesSignal()) {
            signal.refreshSignal(level, pos, before);
        } else if (before.getBlock() instanceof CityFixtureBlock fixture && fixture.isVacantMember(before)) {
            level.removeBlock(pos.immutable(), false);
        } else if (before.getBlock() instanceof SchoolBlock school) {
            after = school.refreshJoin(level, pos, before);
        } else if (before.getBlock() instanceof ShrineBoundaryBlock wall) {
            after = wall.connect(before, level, pos);
        } else if (before.getBlock() instanceof ShrineRopeBlock rope) {
            after = rope.connect(before, level, pos);
        } else if (before.getBlock() instanceof ShrineRitualBlock.FortuneRack rack) {
            after = rack.connect(before, level, pos);
        } else if (before.getBlock() instanceof DirectionBoardBlock board) {
            board.refreshAssembly(level, pos, before);
        } else if (before.getBlock() instanceof ConnectedPanelBlock panel) {
            after = panel.reconnect(before, level, pos, local);
        } else if (before.getBlock() instanceof MeshTransitionPostBlock post) {
            after = post.connect(before, level, pos);
        } else if (before.getBlock() instanceof EdgeLineBlock edge) {
            after = edge.reconnect(before, level, pos, local);
        } else if (before.getBlock() instanceof OfficeDeskBlock desk) {
            after = desk.connect(before, level, pos);
        } else if (before.getBlock() instanceof StreetBlock wall && wall.connectsGardenWall()) {
            after = wall.connect(before, level, pos);
        } else if (StreetBlock.isAccessConnector(before) && before.getBlock() instanceof StreetBlock access) {
            if (access.isDoorLanding()) of(level).landing(pos, true);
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
                var next = Conn.peek(level, neighbor);
                if (next != null) after = post.connect(after, side, next);
            }
        } else if (RailBogeyBlock.needsFloor(before)) {
            after = RailBogeyBlock.matchCarFloor(before, level, pos);
        }
        if (after != before) level.setBlock(pos.immutable(), after, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        // Pre-fix saves can store a lit pose with a dark lightmap. Recheck only affected sources,
        // in the existing published-chunk pass; no block replacement, neighbour broadcast or force load.
        if ((after.getBlock() instanceof CityFixtureBlock || after.getBlock() instanceof SchoolBlock)
                && after.getLightEmission() > 0 && level.getBrightness(LightLayer.BLOCK, pos) < after.getLightEmission()) {
            level.getChunkSource().getLightEngine().checkBlock(pos.immutable());
        }
    }

}
