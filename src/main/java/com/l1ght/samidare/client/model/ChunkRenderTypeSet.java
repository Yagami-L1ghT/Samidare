package com.l1ght.samidare.client.model;

import java.util.*;
import net.minecraft.client.renderer.rendertype.RenderType;

public record ChunkRenderTypeSet(List<RenderType> layers) implements Iterable<RenderType> {
    public static ChunkRenderTypeSet of(RenderType... types) { return of(Arrays.asList(types)); }
    public static ChunkRenderTypeSet of(Collection<RenderType> types) { return new ChunkRenderTypeSet(types.stream().distinct().toList()); }
    public static ChunkRenderTypeSet none() { return of(); }
    public static ChunkRenderTypeSet union(ChunkRenderTypeSet a, ChunkRenderTypeSet b) {
        return new ChunkRenderTypeSet(java.util.stream.Stream.concat(a.layers.stream(),b.layers.stream()).distinct().toList());
    }
    public boolean contains(RenderType type) { return layers.contains(type); }
    public Iterator<RenderType> iterator() { return layers.iterator(); }
}
