package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import java.util.Collections;
import java.util.IdentityHashMap;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.util.FastColor;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;

final class ShinkansenLighting {
    private ShinkansenLighting() {}

    static void apply(ModelEvent.ModifyBakingResult event) {
        var shaded = Collections.newSetFromMap(new IdentityHashMap<BakedQuad, Boolean>());
        var random = RandomSource.create(0);
        event.getModels().forEach((id, model) -> {
            String path = id.id().getPath();
            if (!id.id().getNamespace().equals(Samidare.MOD_ID) || !path.startsWith("shinkansen_")
                    || !path.contains("_nose_")) return;
            for (var quad : model.getQuads(null, null, random, ModelData.EMPTY, null)) {
                if (!quad.isShade() && shaded.add(quad)) shadeVertices(quad);
            }
        });
    }

    private static void shadeVertices(BakedQuad quad) {
        // Blend the vanilla face shades using the rotated vertex normals.
        var vertices = quad.getVertices();
        for (int offset = 0; offset < vertices.length; offset += IQuadTransformer.STRIDE) {
            int normal = vertices[offset + IQuadTransformer.NORMAL];
            int x = (byte) normal, y = (byte) (normal >> 8), z = (byte) (normal >> 16);
            int lengthSquared = x * x + y * y + z * z;
            if (lengthSquared == 0) continue;
            float shade = (.6f * x * x + (y < 0 ? .5f : 1f) * y * y + .8f * z * z) / lengthSquared;
            int gray = Math.round(255 * shade);
            int color = offset + IQuadTransformer.COLOR;
            vertices[color] = FastColor.ARGB32.multiply(vertices[color], 0xff000000 | gray * 0x010101);
        }
    }
}
