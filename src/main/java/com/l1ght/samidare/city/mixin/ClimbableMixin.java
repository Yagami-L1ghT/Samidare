package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.block.ManholeBlock;
import com.l1ght.samidare.city.CityFixtureBlock;
import com.l1ght.samidare.urban.StreetBlock;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class ClimbableMixin {
    @Shadow private Optional<BlockPos> lastClimbablePos;

    @Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
    private void samidare$checkClimbable(CallbackInfoReturnable<Boolean> result) {
        var entity = (LivingEntity)(Object)this;
        if (entity.isSpectator()) return;
        var pos = entity.blockPosition();
        var level = entity.level();
        var state = level.getBlockState(pos);
        var block = state.getBlock();
        if (block instanceof ManholeBlock || block instanceof CityFixtureBlock city && city.isLadder(state, level, pos, entity)
                || block instanceof StreetBlock street && street.isLadder(state, level, pos, entity)) {
            lastClimbablePos = Optional.of(pos);
            result.setReturnValue(true);
        }
    }
}
