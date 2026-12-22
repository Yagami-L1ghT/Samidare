package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.court.CourtStore;
import com.l1ght.samidare.tabletop.SurfaceStore;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.storage.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Carry just our two compounds across both halves of the asynchronous 26.1 chunk codec. */
@Mixin(SerializableChunkData.class)
abstract class SurfaceStorageMixin {
    @Unique private CompoundTag samidare$extras;
    @Inject(method="parse",at=@At("RETURN"))
    private static void samidare$parse(LevelHeightAccessor height,PalettedContainerFactory factory,CompoundTag root,
                                        CallbackInfoReturnable<SerializableChunkData> result){
        if(result.getReturnValue()==null)return;
        var extras=new CompoundTag();
        for(var key:java.util.List.of("samidare:tabletop","samidare:court_lines"))
            root.getCompound(key).ifPresent(value->extras.put(key,value.copy()));
        if(!extras.isEmpty())((SurfaceStorageMixin)(Object)result.getReturnValue()).samidare$extras=extras;
    }
    @Inject(method="read",at=@At("RETURN"))
    private void samidare$read(ServerLevel level,PoiManager poi,RegionStorageInfo info,ChunkPos pos,CallbackInfoReturnable<ProtoChunk> result){
        if(samidare$extras==null)return;
        SurfaceStore.loadChunk(result.getReturnValue(),samidare$extras);
        CourtStore.loadChunk(result.getReturnValue(),samidare$extras);
    }
    @Inject(method="copyOf",at=@At("RETURN"))
    private static void samidare$capture(ServerLevel level,ChunkAccess chunk,CallbackInfoReturnable<SerializableChunkData> result){
        var extras=new CompoundTag();
        SurfaceStore.saveChunk(chunk,extras);CourtStore.saveChunk(chunk,extras);
        if(!extras.isEmpty())((SurfaceStorageMixin)(Object)result.getReturnValue()).samidare$extras=extras;
    }
    @Inject(method="write",at=@At("RETURN"))
    private void samidare$write(CallbackInfoReturnable<CompoundTag> result){
        if(samidare$extras!=null)result.getReturnValue().merge(samidare$extras);
    }
}
