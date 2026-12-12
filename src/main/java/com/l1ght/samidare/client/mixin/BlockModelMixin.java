package com.l1ght.samidare.client.mixin;

import com.google.gson.JsonObject;
import com.l1ght.samidare.client.SceneModels;
import com.l1ght.samidare.client.model.ModelSource;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockModel.class)
abstract class BlockModelMixin implements ModelSource {
    @Shadow protected BlockModel parent;
    @Unique private JsonObject samidare$source;
    @Override public JsonObject samidare$json() { return samidare$source; }
    @Override public void samidare$setJson(JsonObject json) { samidare$source = json; }
    @Override public BlockModel samidare$parent() { return parent; }

    @Inject(method = "bake(Lnet/minecraft/client/resources/model/ModelBaker;Lnet/minecraft/client/renderer/block/model/BlockModel;Ljava/util/function/Function;Lnet/minecraft/client/resources/model/ModelState;Lnet/minecraft/resources/ResourceLocation;Z)Lnet/minecraft/client/resources/model/BakedModel;", at = @At("RETURN"), cancellable = true)
    private void samidare$bake(ModelBaker baker, BlockModel owner, Function<Material, TextureAtlasSprite> sprites,
                               ModelState state, net.minecraft.resources.ResourceLocation id, boolean depth, CallbackInfoReturnable<BakedModel> result) {
        var model = (BlockModel)(Object)this;
        if (model.name == null || !model.name.startsWith("samidare:")) return;
        var baked = SceneModels.bake(model, baker, sprites, state, result.getReturnValue());
        if (baked != null) result.setReturnValue(baked);
    }
}
