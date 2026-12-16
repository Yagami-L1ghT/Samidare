package com.l1ght.samidare.city.mixin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(net.minecraft.world.level.chunk.storage.ChunkSerializer.class)
abstract class SurfaceStorageMixin {
    @Inject(method="write",at=@At("RETURN"))
    private static void samidare$write(ServerLevel level,net.minecraft.world.level.chunk.ChunkAccess chunk,CallbackInfoReturnable<CompoundTag> cir) {
        com.l1ght.samidare.tabletop.SurfaceStore.saveChunk(chunk,cir.getReturnValue());
        com.l1ght.samidare.court.CourtStore.saveChunk(chunk,cir.getReturnValue());
    }
    @Inject(method="read",at=@At("RETURN"))
    private static void samidare$read(ServerLevel level,net.minecraft.world.entity.ai.village.poi.PoiManager poi,net.minecraft.world.level.chunk.storage.RegionStorageInfo info,
            net.minecraft.world.level.ChunkPos pos,CompoundTag tag,CallbackInfoReturnable<net.minecraft.world.level.chunk.ProtoChunk> cir) {
        com.l1ght.samidare.tabletop.SurfaceStore.loadChunk(cir.getReturnValue(),tag);
        com.l1ght.samidare.court.CourtStore.loadChunk(cir.getReturnValue(),tag);
    }
}
