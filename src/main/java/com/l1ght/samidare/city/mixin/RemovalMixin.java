package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.port.Removal;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The first block identity test is after section replacement but before entity removal, even for non-BE blocks. */
@Mixin(LevelChunk.class)
abstract class RemovalMixin {
    @Inject(method = "setBlockState", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/level/block/state/BlockState;is(Ljava/lang/Object;)Z"))
    private void samidare$beforeRemoval(BlockPos pos, BlockState next, int flags, CallbackInfoReturnable<BlockState> cir,
            @Local(ordinal = 1) BlockState previous) {
        if (previous.getBlock() instanceof Removal hook && previous.getBlock() != next.getBlock()) {
            var level = ((LevelChunk)(Object)this).getLevel();
            if (!level.isClientSide()) hook.samidare$removed(previous, level, pos, next, (flags & Block.UPDATE_MOVE_BY_PISTON) != 0);
        }
    }
}
