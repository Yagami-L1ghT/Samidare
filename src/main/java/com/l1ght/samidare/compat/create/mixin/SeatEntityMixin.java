package com.l1ght.samidare.compat.create.mixin;

import com.l1ght.samidare.block.CabSeat;
import com.simibubi.create.content.contraptions.actors.seat.SeatEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SeatEntity.class, remap = false)
abstract class SeatEntityMixin {
    @Inject(method = {"getDismountLocationForPassenger", "method_24829"}, at = @At("RETURN"), cancellable = true)
    private void samidare$leaveCabSeat(LivingEntity passenger, CallbackInfoReturnable<Vec3> result) {
        var seat = (SeatEntity) (Object) this;
        var pos = seat.blockPosition();
        var level = seat.level();
        var state = level.getBlockState(pos);
        if (CabSeat.isDriverSeat(state.getBlock())) {
            Vec3 exit = CabSeat.findExit(level, passenger, pos, state, point -> true);
            if (exit != null) result.setReturnValue(exit);
        }
    }
}
