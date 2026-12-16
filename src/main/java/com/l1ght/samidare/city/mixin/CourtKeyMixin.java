package com.l1ght.samidare.city.mixin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(net.minecraft.client.KeyboardHandler.class)
abstract class CourtKeyMixin {
    @Inject(method="keyPress",at=@At("HEAD"))
    private void samidare$undo(long window,int key,int scancode,int action,int mods,CallbackInfo ci) {
        if (window==net.minecraft.client.Minecraft.getInstance().getWindow().getWindow())
            com.l1ght.samidare.client.CourtClient.key(key,action);
    }
}
