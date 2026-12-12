package com.l1ght.samidare.compat.create.mixin;

import com.l1ght.samidare.compat.create.SamidareBogey;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only extend the Create bogey type; 1.20.1 has no add-valid-blocks registration event. */
@Mixin(BlockEntityType.class)
abstract class BogeyTypeMixin {
    @Inject(method = "isValid", at = @At("RETURN"), cancellable = true)
    private void samidare$acceptBogey(BlockState state, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() && state.getBlock() instanceof SamidareBogey.Low bogey
                && (Object) this == bogey.getBlockEntityType()) result.setReturnValue(true);
    }
}
