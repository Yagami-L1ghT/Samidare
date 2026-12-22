package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.client.RoofWallModel.Surface;
import com.l1ght.samidare.urban.StreetBlock;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;

/** Never walk out of a worker's render region. Discover whole face-connected components on the client thread. */
@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class ApartmentFinish {
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST,
            Direction.DOWN, Direction.UP};
    private static volatile ApartmentFinish active = new ApartmentFinish();
    private final Set<BlockPos> requests = ConcurrentHashMap.newKeySet();
    private final Set<ChunkPos> boundaries = new HashSet<>();
    private static final Surface[] DEFAULT = new Surface[0];
    private volatile Map<BlockPos, Surface[]> published = Map.of();

    static boolean accepts(BlockState state) {
        if (!(state.getBlock() instanceof StreetBlock)) return false;
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return id.startsWith("apartment_access_deck_") || id.startsWith("apartment_parapet_balcony_")
                || id.startsWith("apartment_stair_core_");
    }

    static ModelData lookup(BlockPos pos, ModelData base) {
        var current = active;
        var faces = current.published.get(pos);
        if (faces == null) current.requests.add(pos.immutable());
        return RoofWallModel.withApartment(base, faces == DEFAULT ? null : faces);
    }

    static void reload() { active = new ApartmentFinish(); }
    @SubscribeEvent public static void leave(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) reload();
    }
    @SubscribeEvent public static void load(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ClientLevel) active.boundaries.add(event.getChunk().getPos());
    }
    @SubscribeEvent public static void unload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) active.boundaries.add(event.getChunk().getPos());
    }

    public static void changed(ClientLevel level, BlockPos pos, BlockState before, BlockState after) {
        var index = active;
        if (before == after || level != Minecraft.getInstance().level) return;
        if (accepts(before) || accepts(after)) index.requests.add(pos.immutable());
        if (index.published.isEmpty()) return;
        for (Direction d : SIDES) {
            var next = pos.relative(d);
            if (index.published.containsKey(next)) index.requests.add(next);
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        var level = Minecraft.getInstance().level;
        if (level != null) active.update(level);
    }

    private void update(ClientLevel level) {
        if (!boundaries.isEmpty()) {
            for (var pos : published.keySet()) {
                if (boundaries.contains(new ChunkPos(pos))) requests.add(pos);
                else for (var d : Direction.Plane.HORIZONTAL) {
                    if (boundaries.contains(new ChunkPos(pos.relative(d)))) { requests.add(pos); break; }
                }
            }
            boundaries.clear();
        }
        if (requests.isEmpty()) return;
        var changed = new HashSet<>(requests);
        requests.removeAll(changed);
        var result = new HashMap<>(published);
        var seen = new HashSet<BlockPos>();
        var sections = new HashSet<Long>();
        for (var pos : changed) {
            if (!seen.add(pos)) continue;
            if (!member(level, pos)) { result.remove(pos); continue; }
            var component = new java.util.TreeSet<BlockPos>();
            var visit = new ArrayDeque<BlockPos>();
            visit.add(pos);
            while (!visit.isEmpty()) {
                var p = visit.remove();
                component.add(p);
                for (var d : SIDES) {
                    var next = p.relative(d);
                    if (seen.contains(next) || !member(level, next)) continue;
                    seen.add(next);
                    visit.add(next);
                }
            }
            // Seed only from real solids, never from last tick. Sorted seeds break equal-distance ties.
            var sources = new HashMap<BlockPos, Surface[]>();
            for (var p : component) {
                for (var d : SIDES) {
                    var next = p.relative(d);
                    if (component.contains(next)) continue;
                    var faces = RoofWallModel.apartmentSource(level, next);
                    if (faces != null) { sources.put(p, faces); visit.add(p); break; }
                }
            }
            while (!visit.isEmpty()) {
                var p = visit.remove();
                for (var d : SIDES) {
                    var next = p.relative(d);
                    if (component.contains(next) && sources.putIfAbsent(next, sources.get(p)) == null) visit.add(next);
                }
            }
            for (var p : component) {
                var faces = sources.getOrDefault(p, DEFAULT);
                var old = result.put(p, faces);
                if (!Arrays.equals(old, faces) && !(old == null && faces == DEFAULT)) sections.add(SectionPos.asLong(p));
            }
        }
        published = Map.copyOf(result);
        for (long s : sections) Minecraft.getInstance().levelRenderer.setSectionDirty(SectionPos.x(s), SectionPos.y(s), SectionPos.z(s));
    }

    private static boolean member(ClientLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && accepts(level.getBlockState(pos));
    }
}
