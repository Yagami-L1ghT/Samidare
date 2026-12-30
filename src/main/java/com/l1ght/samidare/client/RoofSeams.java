package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.client.RoofWallModel.Surface;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/** An immutable surface sample per continuous roof column crossing a render-section floor.
 * Workers request only the seam, never the live world or a chunk outside their slice. */
@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class RoofSeams {
    private static volatile RoofSeams active = new RoofSeams();
    private final Set<BlockPos> pending = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<Long, ConcurrentHashMap<BlockPos, Optional<Surface[]>>> chunks = new ConcurrentHashMap<>();

    private RoofSeams() {}

    static Surface[] lookup(BlockPos seam) {
        var index = active;
        var chunk = index.chunks.get(ChunkPos.asLong(seam));
        var faces = chunk == null ? null : chunk.get(seam);
        if (faces != null) return faces.orElse(null);
        index.pending.add(seam.immutable());
        return null;
    }

    static void changed(BlockPos changed, int topExclusive) {
        var index = active;
        if (index.chunks.isEmpty()) return;
        int first = (changed.getY() + 15) & ~15;
        if (first >= topExclusive) return;
        var chunk = index.chunks.get(ChunkPos.asLong(changed));
        if (chunk == null) return;
        for (int y = first; y < topExclusive; y += 16) {
            var seam = new BlockPos(changed.getX(), y, changed.getZ());
            if (chunk.remove(seam) != null) index.pending.add(seam);
        }
    }

    static void reload() { active = new RoofSeams(); }

    @SubscribeEvent public static void leave(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) reload();
    }

    @SubscribeEvent public static void drop(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) active.chunks.remove(event.getChunk().getPos().toLong());
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var index = active;
        if (index.pending.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level != null) index.drain(mc, mc.level);
    }

    private void drain(Minecraft mc, ClientLevel level) {
        var dirty = new HashSet<Long>();
        int budget = 96;
        for (var seam : pending) {
            if (budget-- == 0) break;
            pending.remove(seam);
            if (!level.hasChunkAt(seam) || !RoofWallModel.hasWall(level, seam, level.getBlockState(seam))) continue;
            var below = seam.below();
            if (!RoofWallModel.hasWall(level, below, level.getBlockState(below))) continue;
            var chunk = chunks.computeIfAbsent(ChunkPos.asLong(seam), key -> new ConcurrentHashMap<>());
            if (chunk.containsKey(seam)) continue;
            var sample = RoofWallModel.sampleSeam(level, seam);
            chunk.put(seam, Optional.ofNullable(sample));
            dirty.add(SectionPos.asLong(seam));
        }
        for (long section : dirty) mc.levelRenderer.setSectionDirty(SectionPos.x(section), SectionPos.y(section), SectionPos.z(section));
    }
}
