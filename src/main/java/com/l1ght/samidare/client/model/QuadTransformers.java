package com.l1ght.samidare.client.model;

import com.mojang.math.Transformation;
import java.util.List;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.neoforged.neoforge.client.model.quad.QuadTransforms;

/** Transform both per-face offsets and immutable meshes with NeoForge's native 26.1 transform. */
public record QuadTransformers(Transformation transform) {
    public static QuadTransformers applying(Transformation transform) {return new QuadTransformers(transform);}
    public BakedQuad process(BakedQuad quad) {return QuadTransforms.applyTransformation(quad, transform);}
    public List<BakedQuad> process(List<BakedQuad> quads) {return quads.stream().map(this::process).toList();}
}
