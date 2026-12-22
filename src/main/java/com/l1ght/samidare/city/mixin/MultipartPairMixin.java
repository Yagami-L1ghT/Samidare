package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.client.sra.MultipartRule;
import net.minecraft.client.renderer.block.dispatch.multipart.MultiPartModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An already baked selector can be shared only for identical predicate and model objects. */
@Mixin(MultiPartModel.Selector.class)
abstract class MultipartPairMixin {
    @Inject(method = "with", at = @At("RETURN"), cancellable = true)
    private <S> void samidare$share(S model, CallbackInfoReturnable<MultiPartModel.Selector<S>> cir) {
        var entry = cir.getReturnValue();
        if (entry.condition() instanceof MultipartRule rule) {
            @SuppressWarnings("unchecked") var shared = (MultiPartModel.Selector<S>) rule.share(entry);
            if (shared != entry) cir.setReturnValue(shared);
        }
    }
}
