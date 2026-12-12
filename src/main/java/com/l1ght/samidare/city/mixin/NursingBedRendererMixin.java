package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.city.CityFixtureBlock;
import com.l1ght.samidare.city.CityFixtureSeats;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class NursingBedRendererMixin {
    @Shadow protected EntityModel<?> model;
    @Unique private static final float SAMIDARE_PILLOW_LIFT = 3.15f;

    @Unique
    private static Direction samidare$bedDirection(LivingEntity entity) {
        if (!entity.hasPose(Pose.SLEEPING) || entity.getSleepingPos().isEmpty()) return null;
        var head = entity.getSleepingPos().get();
        var state = entity.level().getBlockState(head);
        return state.getBlock() instanceof CityFixtureBlock block && block.isBed(state, entity.level(), head, entity)
                ? state.getValue(CityFixtureBlock.FACING) : null;
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER))
    private void samidare$fitMattressLength(LivingEntity entity, float yaw, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light, CallbackInfo callback) {
        if (!(model instanceof PlayerModel<?>)) return;
        var facing = samidare$bedDirection(entity);
        if (facing == null) return;
        float length = CityFixtureSeats.bedLengthScale(entity);
        pose.scale(facing.getAxis() == Direction.Axis.X ? length : 1, 1, facing.getAxis() == Direction.Axis.Z ? length : 1);
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER))
    private void samidare$restOnPillow(LivingEntity entity, float yaw, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light, CallbackInfo callback) {
        if (!(model instanceof PlayerModel<?> player) || samidare$bedDirection(entity) == null) return;
        player.head.z -= SAMIDARE_PILLOW_LIFT;
        player.head.xRot = 0;
        player.head.yRot = 0;
        player.hat.copyFrom(player.head);
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void samidare$restoreHead(LivingEntity entity, float yaw, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light, CallbackInfo callback) {
        if (!(model instanceof PlayerModel<?> player) || samidare$bedDirection(entity) == null) return;
        player.head.z += SAMIDARE_PILLOW_LIFT;
        player.hat.copyFrom(player.head);
    }
}
