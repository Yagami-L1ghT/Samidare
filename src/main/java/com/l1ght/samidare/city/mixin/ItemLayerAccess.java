package com.l1ght.samidare.city.mixin;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemStackRenderState.LayerRenderState.class)
public interface ItemLayerAccess {
    @Accessor("itemTransform") ItemTransform samidare$transform();
    @Accessor("localTransform") Matrix4f samidare$local();
}
