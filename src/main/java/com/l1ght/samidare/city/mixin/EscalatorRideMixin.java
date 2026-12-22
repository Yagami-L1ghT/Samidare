package com.l1ght.samidare.city.mixin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(net.minecraft.client.player.LocalPlayer.class)
abstract class EscalatorRideMixin {
    @Inject(method="tick", at=@At(value="INVOKE",
            target="Lnet/minecraft/client/player/AbstractClientPlayer;tick()V", shift=At.Shift.AFTER))
    private void samidare$ride(CallbackInfo ci) {
        com.l1ght.samidare.client.EscalatorMotion.ride((net.minecraft.client.player.LocalPlayer)(Object)this);
    }
}
