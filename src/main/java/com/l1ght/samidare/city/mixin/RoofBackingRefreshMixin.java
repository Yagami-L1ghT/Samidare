package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.client.RoofWallModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class RoofBackingRefreshMixin {
    @Inject(method = "blockChanged", at = @At("TAIL"))
    private void samidare$refreshBacking(BlockGetter level, BlockPos pos, BlockState before, BlockState after,
                                         int flags, CallbackInfo callback) {
        if (level instanceof ClientLevel clientLevel) {
            RoofWallModel.refreshStack(clientLevel, pos);
            com.l1ght.samidare.client.ApartmentFinish.changed(clientLevel, pos, before, after);
            com.l1ght.samidare.client.PlacementPreview.changed(clientLevel, pos);
            com.l1ght.samidare.client.terminal.TerminalClient.guideBlockChanged(clientLevel, pos);
        }
    }
}
