package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.urban.StreetBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class AccessSupportRefreshMixin {
    @Inject(method = "onBlockStateChange", at = @At("TAIL"))
    private void samidare$refreshAccess(BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo info) {
        StreetBlock.refreshAccessNear((ServerLevel) (Object) this, pos, oldState, newState);
    }
}
