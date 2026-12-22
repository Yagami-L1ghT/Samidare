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
    @Inject(method = "findRespawnAndUseSpawnBlock", at = @At("HEAD"), cancellable = true)
    private static void samidare$bed(ServerLevel level, BlockPos pos, float yaw, boolean forced, boolean consume,
                                     CallbackInfoReturnable<Optional<ServerPlayer.RespawnPosAngle>> result) {
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof com.l1ght.samidare.home.HomeBlock bed
                && BedBlock.canSetSpawn(level) && bed.isBed(state,level,pos,null)) {
            result.setReturnValue(BedBlock.findStandUpPosition(EntityType.PLAYER,level,pos,bed.getBedDirection(state,level,pos),yaw).map(at -> ServerPlayer.RespawnPosAngle.of(at, pos)));
            return;
        }
        if (state.getBlock() instanceof FurnitureBedBlock && BedBlock.canSetSpawn(level)) {
            result.setReturnValue(BedBlock.findStandUpPosition(EntityType.PLAYER, level, pos,
                    state.getValue(FurnitureBedBlock.FACING), yaw).map(at -> ServerPlayer.RespawnPosAngle.of(at, pos)));
        }
    }
}
