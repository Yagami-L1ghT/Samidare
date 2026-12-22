package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.city.CityFixtureBlock;
import com.l1ght.samidare.city.CityFixtureSeats;
import com.l1ght.samidare.client.Nursing261;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class NursingBedRendererMixin {
    @Inject(method="extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at=@At("TAIL"))
    private void samidare$fitBed(LivingEntity entity, LivingEntityRenderState state,float partial,CallbackInfo ci){
        if(!(state instanceof Nursing261 bed))return;
        bed.samidare$bed(null,1);
        if(!entity.hasPose(Pose.SLEEPING) || entity.getSleepingPos().isEmpty())return;
        var support=entity.level().getBlockState(entity.getSleepingPos().get());
        if(support.getBlock() instanceof CityFixtureBlock block && block.isBed(support, entity.level(), entity.getSleepingPos().get(), entity)){
            state.bedOrientation=support.getValue(CityFixtureBlock.FACING);
            bed.samidare$bed(state.bedOrientation,CityFixtureSeats.bedLengthScale(entity));
        }
    }
    @Inject(method="submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",ordinal=0,shift=At.Shift.AFTER))
    private void samidare$fitMattressLength(LivingEntityRenderState state,PoseStack pose,SubmitNodeCollector nodes,CameraRenderState camera,CallbackInfo ci){
        if(!(state instanceof Nursing261 bed) || bed.samidare$orientation()==null)return;
        var axis=bed.samidare$orientation().getAxis();float length=bed.samidare$bedScale();
        pose.scale(axis==Direction.Axis.X?length:1,1,axis==Direction.Axis.Z?length:1);
    }
}
