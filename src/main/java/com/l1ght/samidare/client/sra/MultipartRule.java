package com.l1ght.samidare.client.sra;

import java.lang.ref.WeakReference;
import java.util.function.Predicate;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.commons.lang3.tuple.ImmutablePair;

/** One Samidare selector within one resource load. The pair must not keep a model
 * alive through a cached predicate. Never share a selector list or its state cache. */
public final class MultipartRule implements Predicate<BlockState> {
    private final Predicate<BlockState> predicate;
    private volatile WeakReference<ImmutablePair<?, ?>> first;

    public MultipartRule(Predicate<BlockState> predicate) { this.predicate = predicate; }
    @Override public boolean test(BlockState state) { return predicate.test(state); }

    public ImmutablePair<?, ?> share(ImmutablePair<?, ?> pair) {
        var ref = first;
        var cached = ref == null ? null : ref.get();
        if (cached == null) first = new WeakReference<>(pair);
        // Some packs and wrappers supply a distinct model per state. Identity, not equals.
        else if (cached.getLeft() == pair.getLeft() && cached.getRight() == pair.getRight()) return cached;
        return pair;
    }
}
