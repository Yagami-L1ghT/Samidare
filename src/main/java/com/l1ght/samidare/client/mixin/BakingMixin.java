package com.l1ght.samidare.client.mixin;

import com.l1ght.samidare.client.SamidareClient;
import com.l1ght.samidare.client.model.ModelEvent;
import net.minecraft.client.resources.model.*;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelBakery.class)
abstract class BakingMixin {
    @Inject(method = "bakeModels", at = @At("RETURN"))
    private void samidare$wrap(ModelBakery.TextureGetter textures, CallbackInfo ci) {
        var models = ((ModelBakery)(Object)this).getBakedTopLevelModels();
        var id = ModelEvent.standalone(ResourceLocation.fromNamespaceAndPath("samidare", "block/floor"));
        SamidareClient.floorModels(new ModelEvent.ModifyBakingResult(models, material -> textures.get(id, material)));
    }
}
