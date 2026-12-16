package com.l1ght.samidare.city.mixin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(net.minecraft.server.level.ChunkMap.class)
abstract class SurfaceSyncMixin {
    @Inject(method="playerLoadedChunk",at=@At("RETURN"))
    private void samidare$sync(net.minecraft.server.level.ServerPlayer player, org.apache.commons.lang3.mutable.MutableObject<?> packet, LevelChunk chunk, CallbackInfo ci) {
        com.l1ght.samidare.tabletop.SurfacePackets.snapshot(player,chunk);
        com.l1ght.samidare.court.CourtPackets.snapshot(player,chunk);
    }
}
