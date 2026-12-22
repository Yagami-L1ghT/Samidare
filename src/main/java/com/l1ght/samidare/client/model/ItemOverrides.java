package com.l1ght.samidare.client.model;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Inventory variant selector used by the street kit's held-recipe mesh cache. */
public abstract class ItemOverrides {
    public static final ItemOverrides EMPTY = new ItemOverrides() {
        @Override public SceneModel resolve(SceneModel base, ItemStack stack, ClientLevel level, LivingEntity entity, int seed) { return base; }
    };
    public abstract SceneModel resolve(SceneModel base, ItemStack stack, ClientLevel level, LivingEntity entity, int seed);
}
