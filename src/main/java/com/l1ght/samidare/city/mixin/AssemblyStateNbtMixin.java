package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.block.LegacyAssemblyStates;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Structures, building guides and the multi-block cleanup journal use the direct NBT reader. */
@Mixin(NbtUtils.class)
abstract class AssemblyStateNbtMixin {
    @ModifyVariable(method = "readBlockState", at = @At("HEAD"), argsOnly = true)
    private static CompoundTag samidare$readLegacyAssemblyStates(CompoundTag tag) {
        return LegacyAssemblyStates.upgrade(tag);
    }
}
