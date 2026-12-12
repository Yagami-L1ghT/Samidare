package com.l1ght.samidare.client.model;

import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.resources.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;

public final class ModelEvent {
    private ModelEvent() {}
    public interface RegisterAdditional { void register(ModelResourceLocation location); }
    public record ModifyBakingResult(Map<ModelResourceLocation, BakedModel> getModels,
                                     Function<Material, TextureAtlasSprite> getTextureGetter) {}
    public static ModelResourceLocation standalone(ResourceLocation id) {
        return new ModelResourceLocation(id, "fabric_resource");
    }
}
