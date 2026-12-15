package com.l1ght.samidare.city.mixin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(net.minecraft.world.item.BlockItem.class)
abstract class DecorClearanceMixin {
    @Inject(method="canPlace",at=@At("RETURN"),cancellable=true)
    private void samidare$clearance(net.minecraft.world.item.context.BlockPlaceContext ctx,net.minecraft.world.level.block.state.BlockState state,CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && com.l1ght.samidare.tabletop.SurfaceActions.overlaps(ctx.getLevel(),ctx.getClickedPos(),state)) cir.setReturnValue(false);
    }
}
