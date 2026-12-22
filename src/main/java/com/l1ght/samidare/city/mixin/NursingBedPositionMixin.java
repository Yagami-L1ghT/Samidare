package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.city.CityFixtureSeats;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class NursingBedPositionMixin {
    @Inject(method = "setPosToBed", at = @At("HEAD"), cancellable = true)
    private void samidare$placeOnMattress(BlockPos head, CallbackInfo callback) {
        if (!((Object) this instanceof Player player)) return;
        var state = player.level().getBlockState(head);
        var position = state.getBlock() instanceof com.l1ght.samidare.home.HomeBlock home && home.isBed(state,player.level(),head,player)
                ? home.sleeper(state,head) : CityFixtureSeats.sleepingPosition(player.level(), head, player);
        if (position == null) return;
        player.setPos(position);
        callback.cancel();
    }
}
