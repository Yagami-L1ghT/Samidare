package com.l1ght.samidare.client.mixin;

import com.l1ght.samidare.client.model.SceneBake261;
import net.minecraft.client.resources.model.ModelDiscovery;
import net.minecraft.client.resources.model.ResolvableModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Samidare's dynamic parts are not referenced by blockstate or item JSON. */
@Mixin(ModelDiscovery.class)
abstract class SceneDiscoveryMixin {
    @Shadow public abstract void addRoot(ResolvableModel root);
    @Inject(method="resolve",at=@At("HEAD"))
    private void samidare$rootMovingParts(CallbackInfoReturnable<?> callback) {
        addRoot(SceneBake261::resolveMovingParts);
    }
}
