package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.block.LegacyAssemblyStates;
import com.mojang.serialization.Codec;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chunk section palettes use this codec, not NbtUtils.readBlockState. */
@Mixin(BlockState.class)
abstract class AssemblyStateCodecMixin {
    @Shadow @Final @Mutable public static Codec<BlockState> CODEC;

    @Inject(method = "<clinit>", at = @At("RETURN"))
    private static void samidare$readLegacyAssemblyStates(CallbackInfo ci) {
        CODEC = LegacyAssemblyStates.compatibleCodec(CODEC);
    }
}
