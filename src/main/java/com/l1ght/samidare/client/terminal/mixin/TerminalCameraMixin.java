package com.l1ght.samidare.client.terminal.mixin;

import com.l1ght.samidare.client.terminal.TerminalClient;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class TerminalCameraMixin {
    @Shadow protected abstract void setPosition(Vec3 position);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void samidare$focusLaptop(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float tick, CallbackInfo ci) {
        var view = TerminalClient.laptopView();
        if (view == null) return;
        var look = view.look().subtract(view.eye());
        setPosition(view.eye());
        float yaw = (float)(Mth.atan2(-look.x, look.z) * Mth.RAD_TO_DEG);
        float pitch = (float)(-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG);
        setRotation(yaw, pitch);
    }
}
