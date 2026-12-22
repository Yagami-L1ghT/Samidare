package com.l1ght.samidare.client.model;

import com.l1ght.samidare.city.mixin.ItemLayerAccess;
import com.l1ght.samidare.city.mixin.ItemStateAccess;
import net.minecraft.client.renderer.item.ItemStackRenderState;

/** Keep the invoker interface a pure accessor mixin. */
public final class ItemLayers261 {
    private ItemLayers261() {}
    public static ItemLayerAccess first(ItemStackRenderState state) {
        return (ItemLayerAccess)(Object)((ItemStateAccess)(Object)state).samidare$first();
    }
}
