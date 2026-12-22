package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.block.PanelChunkRefresh;
import com.l1ght.samidare.tabletop.SurfaceActions;
import com.l1ght.samidare.urban.StreetBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class AccessSupportRefreshMixin implements PanelChunkRefresh.Owner {
    @Unique private final PanelChunkRefresh samidare$panels = new PanelChunkRefresh();

    @Override public PanelChunkRefresh samidare$panels() { return samidare$panels; }

    // Vanilla/Fabric can return early for equal POI types, even on a block replacement.
    @Inject(method = "updatePOIOnBlockStateChange", at = @At("RETURN"))
    private void samidare$refreshAccess(BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo info) {
        var level = (ServerLevel) (Object) this;
        if (oldState == newState || !level.getServer().isSameThread()) return;
        SurfaceActions.changed(level, pos, oldState, newState);
        com.l1ght.samidare.court.CourtStore.changed(level, pos, oldState, newState);
        StreetBlock.refreshAccessNear(level, pos, oldState, newState);
    }
}
