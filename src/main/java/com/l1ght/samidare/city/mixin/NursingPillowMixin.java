package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.client.Nursing261;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The 26.1 head owns its hat as a child. Apply the lift once after each vanilla pose reset. */
@Mixin(PlayerModel.class)
abstract class NursingPillowMixin {
    @Inject(method="setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at=@At("TAIL"))
    private void samidare$restOnPillow(AvatarRenderState state, CallbackInfo ci){
        if(((Nursing261)(Object)state).samidare$orientation()==null)return;
        var head=((PlayerModel)(Object)this).head;
        head.z-=3.15f;
        head.xRot=0;head.yRot=0;
    }
}
