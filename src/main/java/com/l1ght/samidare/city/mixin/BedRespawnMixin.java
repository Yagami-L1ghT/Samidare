package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.block.FurnitureBedBlock;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.BedBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class BedRespawnMixin {
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method="startSleepInBed",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/attribute/BedRule;canSleep(Lnet/minecraft/world/level/Level;)Z"))
    private boolean samidare$nursingTime(boolean allowed, BlockPos pos) {
        return allowed || com.l1ght.samidare.city.CityFixtureEvents.nursing(((ServerPlayer)(Object)this).level().getBlockState(pos));
    }
    @Inject(method = "findRespawnAndUseSpawnBlock", at = @At("HEAD"), cancellable = true)
    private static void samidare$bed(ServerLevel level, ServerPlayer.RespawnConfig config, boolean consume,
                                     CallbackInfoReturnable<Optional<ServerPlayer.RespawnPosAngle>> result) {
        var pos = config.respawnData().pos();
        float yaw = config.respawnData().yaw();
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof com.l1ght.samidare.home.HomeBlock bed
                && level.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.BED_RULE, pos).canSetSpawn(level) && bed.isBed(state,level,pos,null)) {
            result.setReturnValue(BedBlock.findStandUpPosition(EntityType.PLAYER,level,pos,bed.getBedDirection(state,level,pos),yaw).map(at -> ServerPlayer.RespawnPosAngle.of(at, pos, config.respawnData().pitch())));
            return;
        }
        if (state.getBlock() instanceof FurnitureBedBlock && level.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.BED_RULE, pos).canSetSpawn(level)) {
            result.setReturnValue(BedBlock.findStandUpPosition(EntityType.PLAYER, level, pos,
                    state.getValue(FurnitureBedBlock.FACING), yaw).map(at -> ServerPlayer.RespawnPosAngle.of(at, pos, config.respawnData().pitch())));
        }
    }
}
