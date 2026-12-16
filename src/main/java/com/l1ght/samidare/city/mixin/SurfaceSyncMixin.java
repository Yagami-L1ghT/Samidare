package com.l1ght.samidare.city.mixin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(net.minecraft.server.network.PlayerChunkSender.class)
abstract class SurfaceSyncMixin {
    @Inject(method="sendChunk",at=@At("RETURN"))
    private static void samidare$sync(net.minecraft.server.network.ServerGamePacketListenerImpl connection, ServerLevel level, LevelChunk chunk, CallbackInfo ci) {
        com.l1ght.samidare.tabletop.SurfacePackets.snapshot(connection.player,chunk);
        com.l1ght.samidare.court.CourtPackets.snapshot(connection.player,chunk);
    }
}
