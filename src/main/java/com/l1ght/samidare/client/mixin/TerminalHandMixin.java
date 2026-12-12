package com.l1ght.samidare.client.mixin;

import com.l1ght.samidare.client.terminal.TerminalClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.renderer.GameRenderer.class)
abstract class TerminalHandMixin {
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void samidare$hideHands(CallbackInfo ci) {
        if (TerminalClient.inTerminal()) ci.cancel();
    }
}
