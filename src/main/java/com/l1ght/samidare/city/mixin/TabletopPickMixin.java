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

@Mixin(GameRenderer.class)
abstract class TabletopPickMixin {
    @Inject(method="pick(F)V",at=@At("RETURN"))
    private void samidare$pickPart(float partial,org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        var mc=net.minecraft.client.Minecraft.getInstance();
        if (mc.getCameraEntity() instanceof Player player && mc.gameMode!=null && mc.hitResult!=null
                && mc.hitResult.getType()!=HitResult.Type.ENTITY)
            mc.hitResult=SurfaceTarget.pick(player,partial,mc.gameMode.getPickRange(),mc.hitResult);
    }
}
