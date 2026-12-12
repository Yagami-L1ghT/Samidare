package com.l1ght.samidare.client.mixin;

import com.l1ght.samidare.client.music.MusicClient;
import com.l1ght.samidare.client.terminal.TerminalClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(Minecraft.class)
abstract class ClientInputMixin {
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void samidare$use(CallbackInfo ci) {
        if (TerminalClient.selectOrigin() || MusicClient.click(true)) {
            ci.cancel();
        } else if (Minecraft.getInstance().hitResult instanceof BlockHitResult hit && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            MusicClient.authorizeDeck(hit);
        }
    }
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void samidare$attack(CallbackInfoReturnable<Boolean> ci) {
        if (MusicClient.click(false)) ci.setReturnValue(false);
    }
    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void samidare$hold(boolean held, CallbackInfo ci) {
        if (held && MusicClient.click(false)) ci.cancel();
    }
}
