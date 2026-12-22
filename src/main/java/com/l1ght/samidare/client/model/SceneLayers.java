package com.l1ght.samidare.client.model;

import java.util.*;
import net.minecraft.client.renderer.rendertype.RenderType;

/** Stable order is important when a street has cutout trim and translucent glass. */
public final class SceneLayers extends AbstractSet<RenderType> {
    private final Set<RenderType> passes;
    private SceneLayers(Collection<RenderType> layers) { passes = Collections.unmodifiableSet(new LinkedHashSet<>(layers)); }
    public static SceneLayers of(Collection<RenderType> layers) { return new SceneLayers(layers); }
    public static SceneLayers of(RenderType... layers) { return of(Arrays.asList(layers)); }
    public static SceneLayers none() { return of(); }
    public static SceneLayers union(SceneLayers... sets) {
        Set<RenderType> values = new LinkedHashSet<>();
        for (var set:sets) values.addAll(set);
        return of(values);
    }
    public int size(){return passes.size();}
    public Iterator<RenderType> iterator(){return passes.iterator();}
    public boolean contains(Object type){return passes.contains(type);}
}
