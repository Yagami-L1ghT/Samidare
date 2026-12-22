package com.l1ght.samidare.client.terminal.mixin;

import com.l1ght.samidare.client.terminal.TerminalSurface;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.WindowRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the terminal's nested GUI pass sees the virtual device dimensions and target. */
@Mixin(GuiRenderer.class)
abstract class TerminalGuiMixin {
    @Inject(method="render", at=@At("HEAD"))
    private void samidare$prepareDevice(GpuBufferSlice fog, CallbackInfo ci) {
        TerminalSurface.flush(fog);
    }
    @ModifyExpressionValue(method={"draw", "enableScissor", "preparePictureInPicture", "getGuiScaleInvalidatingItemAtlasIfChanged"},
            at=@At(value="FIELD", target="Lnet/minecraft/client/renderer/state/GameRenderState;windowRenderState:Lnet/minecraft/client/renderer/state/WindowRenderState;"), require=4)
    private WindowRenderState samidare$dimensions(WindowRenderState window) {
        return TerminalSurface.window(window);
    }
    @ModifyExpressionValue(method="draw", at=@At(value="INVOKE", target="Lnet/minecraft/client/Minecraft;getMainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;"))
    private RenderTarget samidare$deviceTarget(RenderTarget main) {
        return TerminalSurface.target(main);
    }
}
