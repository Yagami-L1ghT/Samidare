package com.l1ght.samidare.client.mixin;

import com.l1ght.samidare.client.music.MusicClient;
import com.l1ght.samidare.client.TabletopClient;
import com.l1ght.samidare.client.terminal.TerminalClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(Minecraft.class)
abstract class ClientInputMixin {
    @Inject(method="pickBlock",at=@At("HEAD"),cancellable=true)
    private void samidare$pickDecor(CallbackInfo ci) { if (TabletopClient.input(false,true)) ci.cancel(); }
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void samidare$use(CallbackInfo ci) {
        if (TabletopClient.input(false,false) || TerminalClient.selectOrigin() || MusicClient.click(true)) {
            ci.cancel();
        } else if (Minecraft.getInstance().hitResult instanceof BlockHitResult hit && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            MusicClient.authorizeDeck(hit);
        }
    }
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void samidare$attack(CallbackInfoReturnable<Boolean> ci) {
        if (TabletopClient.input(true,false) || MusicClient.click(false)) ci.setReturnValue(false);
    }
    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void samidare$hold(boolean held, CallbackInfo ci) {
        if (held && (TabletopClient.input(true,false) || MusicClient.click(false))) ci.cancel();
    }
}
