package com.l1ght.samidare.client.mixin;

import com.l1ght.samidare.client.terminal.TerminalClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.gui.Gui.class)
abstract class TerminalHudMixin {
    @Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
    private void samidare$hideCrosshair(CallbackInfo ci) {
        if (TerminalClient.inTerminal()) ci.cancel();
    }
}
