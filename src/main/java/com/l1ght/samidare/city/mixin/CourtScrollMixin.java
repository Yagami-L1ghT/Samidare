package com.l1ght.samidare.city.mixin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(net.minecraft.client.MouseHandler.class)
abstract class CourtScrollMixin {
    @Inject(method="onScroll",at=@At("HEAD"),cancellable=true)
    private void samidare$cycle(long window,double x,double y,CallbackInfo ci) {
        if (window==net.minecraft.client.Minecraft.getInstance().getWindow().getWindow()
                && com.l1ght.samidare.client.CourtClient.scroll(y)) ci.cancel();
    }
}
