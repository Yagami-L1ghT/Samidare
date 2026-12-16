package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.client.sra.MultipartRule;
import net.minecraft.client.resources.model.MultiPartBakedModel;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Optional: a different builder implementation simply uses its own original entries. */
@Mixin(MultiPartBakedModel.Builder.class)
abstract class MultipartPairMixin {
    @ModifyArg(method = "add", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"),
            index = 0, require = 0)
    private Object samidare$reusePair(Object entry) {
        return entry instanceof ImmutablePair<?, ?> pair && pair.getLeft() instanceof MultipartRule rule
                ? rule.share(pair) : entry;
    }
}
