package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.block.BasinWater;
import com.l1ght.samidare.client.BasinWaterRenderer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.20.1 does not expose the fluid-type render callback used by later NeoForge. */
@Mixin(LiquidBlockRenderer.class)
abstract class BasinFluidMixin {
    @Unique private static final BasinWaterRenderer SAMIDARE_BASIN = new BasinWaterRenderer();

    @Inject(method = "tesselate", at = @At("HEAD"), cancellable = true)
    private void samidare$renderBasin(BlockAndTintGetter level, BlockPos pos, VertexConsumer sink, BlockState block,
                                      FluidState fluid, CallbackInfo ci) {
        if (fluid.getType() == BasinWater.WATER.get() && SAMIDARE_BASIN.renderFluid(fluid, level, pos, sink, block)) ci.cancel();
    }
}
