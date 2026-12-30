package com.l1ght.samidare.client.sra;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.client.settings.ClientSettings;
import com.l1ght.samidare.client.sra.StreetDetail.Tier;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;

/**
 * SRA's terrain detail index. Only participating 16^3 sections register, as they bake.
 * Mesh workers never touch the camera, level or config. The client owns invalidation.
 */
@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class SectionLod {
    private static final int BUDGET = 3;
    private static final int MARGIN = 8;
    private static volatile SectionLod active = new SectionLod();
    private final ConcurrentHashMap<Long, Tier> sections = new ConcurrentHashMap<>();
    private final PriorityQueue<Change> pending = new PriorityQueue<>(Comparator.comparing((Change c) -> c.next.ordinal() > c.previous.ordinal())
            .thenComparing(Change::next)
            .thenComparingDouble(Change::distanceSq));
    private volatile View view = new View(Vec3.ZERO, 0);
    private final RenderBudget.Pressure pressure = new RenderBudget.Pressure();
    private int ticks, scopedTicks;
    private final VideoMemory video = new VideoMemory();
    // Diagnostics count decisions, not frames or completed mesh builds.
    private long refreshed, visited, validated, deferred;
    private static final int SETTLE_TICKS = 12;
    private int settling;
    private int lastBudget;

    private record Change(long section, Tier previous, Tier next, double distanceSq) {}
    private record View(Vec3 camera, int radius) {
        double distanceSq(long key) {
            double x = outside(camera.x, SectionPos.x(key));
            double y = outside(camera.y, SectionPos.y(key));
            double z = outside(camera.z, SectionPos.z(key));
            return x*x + y*y + z*z;
        }
        private static double outside(double pos, int section) {
            return Math.max(0, Math.abs(pos - (section * 16 + 8)) - 8);
        }
        Tier tier(double distanceSq, Tier previous) {
            if (radius == 0) return Tier.FULL;
            int near = radius + (previous == Tier.FULL ? MARGIN : 0);
            int far = radius + 32 + (previous == Tier.DISTANT ? 0 : MARGIN);
            if (distanceSq <= near * near) return Tier.FULL;
            return distanceSq <= far * far ? Tier.MEDIUM : Tier.DISTANT;
        }
    }

    private SectionLod() {}

    public static Tier tier(BlockPos pos) {
        var index = active;
        long key = SectionPos.asLong(pos);
        var existing = index.sections.get(key);
        if (existing != null) return existing;
        return index.sections.computeIfAbsent(key, k -> {
            var snapshot = index.view;
            return snapshot.tier(snapshot.distanceSq(k), Tier.FULL);
        });
    }

    @SubscribeEvent public static void leave(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) active = new SectionLod();
    }

    @SubscribeEvent public static void drop(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ClientLevel level)) return;
        var index = active;
        if (index.sections.isEmpty()) return;
        var pos = event.getChunk().getPos();
        for (int y = level.getMinSection(); y < level.getMaxSection(); y++) {
            index.sections.remove(SectionPos.asLong(pos.x, y, pos.z));
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.level != null && mc.gameRenderer.getMainCamera().isInitialized()) active.update(mc);
    }

    private void update(Minecraft mc) {
        ++ticks;
        int base = ClientSettings.lod() ? ClientSettings.radius() : 0;
        // Keep registrations while disabled: the first enable must find baked meshes.
        // Only the slow reconciliation tick needs to look for stale worker entries.
        boolean sweep = ticks % 100 == 0;
        if (base == 0 && view.radius == 0 && pending.isEmpty() && (!sweep || sections.isEmpty())) return;
        var camera = mc.gameRenderer.getMainCamera().getPosition();
        if (ticks % 10 == 0) {
            var heap = Runtime.getRuntime();
            pressure.observe(heap.totalMemory()-heap.freeMemory(), heap.maxMemory());
        }
        if (base != 0 && ticks % 60 == 1) video.sample();
        boolean constrained = pressure.limited() || video.limited();
        if (base != 0 && mc.player != null && mc.player.isScoping()) scopedTicks = 16;
        else if (scopedTicks > 0) scopedTicks--;
        int radius = RenderBudget.projectedRadius(base, mc.options.fov().get(), scopedTicks > 0, constrained);
        boolean setting = view.radius != radius;
        boolean moved = !setting && radius > 0 && ticks % 4 == 0 && camera.distanceToSqr(view.camera) >= 1;
        // Moving away may produce FULL -> MEDIUM -> DISTANT in a few ticks. Never
        // delay a nearer tier. Collapse those outward rebuilds until the camera
        // settles; during sustained travel admit one downgrade every 16 ticks.
        if (setting) settling = 0;
        else if (moved) settling = SETTLE_TICKS;
        boolean settled = !moved && settling > 0 && --settling == 0;
        boolean cruise = settling > 0 && ticks % 16 == 0;
        if (setting || moved || settled || sweep || cruise) {
            var next = new View(camera, radius);
            view = next;
            pending.clear();
            boolean hold = settling > 0 && !cruise;
            sections.forEach((key, previous) -> {
                ++visited;
                if (sweep && !loaded(mc, key)) {
                    sections.remove(key, previous);
                    return;
                }
                double distance = next.distanceSq(key);
                var target = next.tier(distance, previous);
                if (target == previous) return;
                if (hold && target.ordinal() > previous.ordinal()) { ++deferred; return; }
                pending.add(new Change(key, previous, target, distance));
            });
        }
        lastBudget = constrained && radius > 0 ? 1 : BUDGET;
        for (int i = 0; i < lastBudget && !pending.isEmpty(); i++) {
            var change = pending.peek();
            boolean downgrade = change.next.ordinal() > change.previous.ordinal();
            if (settling > 0 && downgrade && !cruise) break;
            pending.remove();
            long k = change.section;
            if (!sweep && !loaded(mc, k)) {
                sections.remove(k, change.previous);
                continue;
            }
            if (sections.replace(k, change.previous, change.next)) {
                ++refreshed;
                mc.levelRenderer.setSectionDirty(SectionPos.x(k), SectionPos.y(k), SectionPos.z(k));
            }
            if (cruise && downgrade) break;
        }
    }

    private boolean loaded(Minecraft mc, long key) {
        ++validated;
        return mc.level.getChunkSource().getChunkNow(SectionPos.x(key), SectionPos.z(key)) != null;
    }
}
