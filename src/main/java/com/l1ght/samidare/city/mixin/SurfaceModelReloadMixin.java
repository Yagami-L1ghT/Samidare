package com.l1ght.samidare.city.mixin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(net.minecraft.client.resources.model.ModelManager.class)
abstract class SurfaceModelReloadMixin {
    @Inject(method="apply", at=@At("RETURN"))
    private void samidare$onModelsApplied(CallbackInfo ci) {
        com.l1ght.samidare.client.SamidareClient.movingModels((net.minecraft.client.resources.model.ModelManager)(Object)this);
    }
}
