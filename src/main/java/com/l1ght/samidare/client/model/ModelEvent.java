package com.l1ght.samidare.client.model;

import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;

public final class ModelEvent {
    private ModelEvent() {}
    public interface RegisterAdditional { void register(ModelIdentifier location); }
    public record ModifyBakingResult(Map<ModelIdentifier, SceneModel> getModels,
                                     Function<Material, TextureAtlasSprite> getTextureGetter) {}
    public static ModelIdentifier standalone(Identifier id) {
        return new ModelIdentifier(id, "fabric_resource");
    }
}
