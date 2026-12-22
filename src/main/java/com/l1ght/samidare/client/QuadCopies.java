package com.l1ght.samidare.client;

import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicReferenceArray;
import com.l1ght.samidare.client.model.SceneQuad;

/** Bounded two-way identity cache for one pure face transform in one resource bake.
 * Terrain workers only publish complete copies. A collision or race can evict a
 * result, never return a different source's face. No per-hit lock or LRU update. */
final class QuadCopies {
    private static final class Entry extends WeakReference<SceneQuad> {
        final SceneQuad copy;
        Entry(SceneQuad source, SceneQuad copy) { super(source); this.copy = copy; }
    }
    private final AtomicReferenceArray<Entry> slots;

    QuadCopies(int limit) {
        slots = new AtomicReferenceArray<>(limit & ~1);
    }
    private int bucket(SceneQuad source) {
        return (System.identityHashCode(source) & 0x7fffffff) % (slots.length() / 2) * 2;
    }
    SceneQuad get(SceneQuad source) {
        int i = bucket(source);
        var recent = slots.get(i);
        if (recent != null && recent.refersTo(source)) return recent.copy;
        var previous = slots.get(i + 1);
        return previous != null && previous.refersTo(source) ? previous.copy : null;
    }
    void put(SceneQuad source, SceneQuad copy) {
        int i = bucket(source);
        var previous = slots.getAndSet(i, new Entry(source, copy));
        if (previous != null && !previous.refersTo(source)) slots.set(i + 1, previous);
    }
}
