package com.l1ght.samidare.city.mixin;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ItemStackRenderState.class)
public interface ItemStateAccess {
    @Invoker("firstLayer") ItemStackRenderState.LayerRenderState samidare$first();
}
