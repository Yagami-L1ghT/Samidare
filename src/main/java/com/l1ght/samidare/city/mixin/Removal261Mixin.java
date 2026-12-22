package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.platform.Removal261;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Run after section replacement but before vanilla drops the previous block entity. */
@Mixin(LevelChunk.class)
abstract class Removal261Mixin {
    @Inject(method="setBlockState", at=@At(value="INVOKE", ordinal=0,
            target="Lnet/minecraft/world/level/block/state/BlockState;is(Ljava/lang/Object;)Z"))
    private void samidare$beforeRemoval(BlockPos pos, BlockState next, int flags, CallbackInfoReturnable<BlockState> result,
                                         @Local(ordinal=1) BlockState previous) {
        if (previous.getBlock() instanceof Removal261 hook) {
            var level = ((LevelChunk)(Object)this).getLevel();
            if (!level.isClientSide()) hook.samidare$removed(previous, level, pos, next, (flags & Block.UPDATE_MOVE_BY_PISTON) != 0);
        }
    }
}
