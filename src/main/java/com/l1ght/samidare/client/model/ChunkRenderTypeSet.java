package com.l1ght.samidare.client.model;

import java.util.*;
import net.minecraft.client.renderer.RenderType;

public record ChunkRenderTypeSet(List<RenderType> layers) implements Iterable<RenderType> {
    public static ChunkRenderTypeSet of(RenderType... types) { return of(Arrays.asList(types)); }
    public static ChunkRenderTypeSet of(Collection<RenderType> types) { return new ChunkRenderTypeSet(types.stream().distinct().toList()); }
    public static ChunkRenderTypeSet none() { return of(); }
    public boolean contains(RenderType type) { return layers.contains(type); }
    public Iterator<RenderType> iterator() { return layers.iterator(); }
}
