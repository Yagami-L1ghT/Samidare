package com.l1ght.samidare.client.mixin;

import com.l1ght.samidare.client.model.SceneBake261;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.client.resources.model.*;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ModelBakery.class)
abstract class BakingMixin {
    @Shadow @Final private Map<Identifier,ResolvedModel> resolvedModels;
    @Shadow @Final private ResolvedModel missingModel;
    @ModifyReturnValue(method="bakeModels",at=@At("RETURN"))
    private CompletableFuture<ModelBakery.BakingResult> samidare$wrap(CompletableFuture<ModelBakery.BakingResult> future,
                                                                       MaterialBaker materials, Executor worker){
        return future.thenApply(result->new SceneBake261(resolvedModels,missingModel,materials,result).decorate());
    }
}
