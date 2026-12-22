package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.client.sra.MultipartRule;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelDispatcher;
import net.minecraft.client.renderer.block.dispatch.multipart.MultiPartModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Reuse the 26.1 selector record only when both predicate and unbaked model are identical. */
@Mixin(BlockStateModelDispatcher.MultiPartDefinition.class)
abstract class MultipartPairMixin {
    @ModifyArg(method="instantiate", at=@At(value="INVOKE", target="Lcom/google/common/collect/ImmutableList$Builder;add(Ljava/lang/Object;)Lcom/google/common/collect/ImmutableList$Builder;"),index=0,require=1)
    private Object samidare$reusePair(Object entry){
        return entry instanceof MultiPartModel.Selector<?> s && s.condition() instanceof MultipartRule rule ? rule.share(s) : entry;
    }
}
