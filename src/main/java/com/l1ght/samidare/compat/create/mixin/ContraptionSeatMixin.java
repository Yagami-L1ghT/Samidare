package com.l1ght.samidare.compat.create.mixin;

import com.l1ght.samidare.block.CabSeat;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = AbstractContraptionEntity.class, remap = false)
abstract class ContraptionSeatMixin {
    @Redirect(method = {"removePassenger", "method_5793"}, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/contraptions/AbstractContraptionEntity;getPassengerPosition(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 samidare$leaveMovingCabSeat(AbstractContraptionEntity vehicle, Entity passenger, float partial) {
        if (!vehicle.level().isClientSide && vehicle instanceof CarriageContraptionEntity && passenger instanceof LivingEntity rider) {
            var contraption = vehicle.getContraption();
            var pos = contraption.getSeatOf(rider.getUUID());
            var info = pos == null ? null : contraption.getBlocks().get(pos);
            if (info != null && CabSeat.isDriverSeat(info.state().getBlock())) {
                Vec3 exit = CabSeat.findExit(contraption.getContraptionWorld(), rider, pos, info.state(), local -> {
                    Vec3 world = vehicle.toGlobalVector(local, partial);
                    return !vehicle.level().getBlockCollisions(rider,
                            rider.getDimensions(Pose.STANDING).makeBoundingBox(world)).iterator().hasNext();
                });
                if (exit != null) return vehicle.toGlobalVector(exit, partial);
            }
        }
        return vehicle.getPassengerPosition(passenger, partial);
    }
}
