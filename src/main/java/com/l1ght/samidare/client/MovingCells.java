package com.l1ght.samidare.client;

import java.util.BitSet;
import java.util.Comparator;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/** Sparse, section-local motion hints published by mesh workers. Never retain a world here. */
final class MovingCells {
    private final Map<Long,BitSet> sections = new ConcurrentHashMap<>();
    void observe(BlockPos p) {
        var set = sections.computeIfAbsent(SectionPos.asLong(p), ignored -> new BitSet());
        synchronized (set) { set.set(SectionPos.sectionRelativePos(p)); }
    }
    void forget(BlockPos p) {
        var set = sections.get(SectionPos.asLong(p));
        if (set != null) synchronized (set) { set.clear(SectionPos.sectionRelativePos(p)); }
    }
    boolean isEmpty() { return sections.isEmpty(); }
    void drop(ClientLevel level, ChunkPos chunk) {
        for (int y=level.getMinSectionY(); y<level.getMaxSectionY() + 1; ++y)
            sections.remove(SectionPos.asLong(chunk.x(),y,chunk.z()));
    }
    record Candidate(BlockPos pos, double distance) {}
    Iterable<Candidate> nearest(Vec3 eye, int range, int budget) {
        var near = new PriorityQueue<Candidate>(Comparator.comparingDouble(Candidate::distance).reversed());
        var centre = SectionPos.of(BlockPos.containing(eye));
        int radius = (range+15)/16;
        for (int x=centre.x()-radius; x<=centre.x()+radius; ++x)
            for (int y=centre.y()-radius; y<=centre.y()+radius; ++y)
                for (int z=centre.z()-radius; z<=centre.z()+radius; ++z) {
                    var set = sections.get(SectionPos.asLong(x,y,z));
                    if (set == null) continue;
                    BitSet snapshot;
                    synchronized (set) {
                        if (set.isEmpty()) continue;
                        snapshot = (BitSet)set.clone();
                    }
                    for (int i=snapshot.nextSetBit(0); i>=0; i=snapshot.nextSetBit(i+1)) {
                        int bx = x*16 + SectionPos.sectionRelativeX((short)i);
                        int by = y*16 + SectionPos.sectionRelativeY((short)i);
                        int bz = z*16 + SectionPos.sectionRelativeZ((short)i);
                        double distance = eye.distanceToSqr(bx+.5,by+.7,bz+.5);
                        if (distance > range*range || near.size()==budget && near.peek().distance<=distance) continue;
                        if (near.size()==budget) near.remove();
                        near.add(new Candidate(new BlockPos(bx,by,bz),distance));
                    }
                }
        return near;
    }
}
