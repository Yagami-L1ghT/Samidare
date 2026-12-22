package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.platform.PlayerGuide;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class PlayerGuideMixin implements PlayerGuide {
    @Unique private CompoundTag samidare$guide = new CompoundTag();
    @Override public CompoundTag samidare$guideData() { return samidare$guide; }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void samidare$read(net.minecraft.world.level.storage.ValueInput nbt, CallbackInfo ci) {
        samidare$guide = nbt.read("samidare:guide", CompoundTag.CODEC).orElseGet(CompoundTag::new);
    }
    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void samidare$write(net.minecraft.world.level.storage.ValueOutput nbt, CallbackInfo ci) {
        if (!samidare$guide.isEmpty()) nbt.store("samidare:guide", CompoundTag.CODEC, samidare$guide.copy());
    }
}
