package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.tabletop.SurfaceTarget;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(net.minecraft.client.player.LocalPlayer.class)
abstract class TabletopPickMixin {
    @Inject(method="pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;",at=@At("RETURN"),cancellable=true)
    private static void samidare$pickPart(Entity camera,double reach,double entityReach,float partial,CallbackInfoReturnable<HitResult> cir) {
        if (camera instanceof Player player) cir.setReturnValue(SurfaceTarget.pick(player,partial,reach,cir.getReturnValue()));
    }
}
