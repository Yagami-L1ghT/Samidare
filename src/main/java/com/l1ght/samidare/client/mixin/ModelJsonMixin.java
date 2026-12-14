package com.l1ght.samidare.client.mixin;

import com.google.gson.*;
import com.l1ght.samidare.client.model.ModelSource;
import java.lang.reflect.Type;
import net.minecraft.client.renderer.block.model.BlockModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.renderer.block.model.BlockModel$Deserializer")
abstract class ModelJsonMixin {
    @Inject(method = "deserialize(Lcom/google/gson/JsonElement;Ljava/lang/reflect/Type;Lcom/google/gson/JsonDeserializationContext;)Lnet/minecraft/client/renderer/block/model/BlockModel;", at = @At("RETURN"))
    private void samidare$read(JsonElement element, Type type, JsonDeserializationContext context,
                               CallbackInfoReturnable<BlockModel> result) {
        var root = element.getAsJsonObject();
        if (ModelSource.loader(root) != null || ModelSource.renderType(root) != null || hasFaceData(root)) {
            ((ModelSource) result.getReturnValue()).samidare$setJson(root);
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private static boolean hasFaceData(JsonObject root) {
        if (!root.has("elements")) return false;
        for (var element : root.getAsJsonArray("elements")) {
            var faces = element.getAsJsonObject().getAsJsonObject("faces");
            if (faces != null) for (var face : faces.entrySet()) {
                if (face.getValue().getAsJsonObject().has("neoforge_data")) return true;
            }
        }
        return false;
    }
}
