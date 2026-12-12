package com.l1ght.samidare.platform;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Minecraft 1.20 persists placed-block properties under BlockStateTag. */
public final class ItemState {
    private ItemState() {}

    public static <T extends Comparable<T>> T get(ItemStack stack, Property<T> key) {
        var tag = stack.getTagElement("BlockStateTag");
        return tag == null ? null : key.getValue(tag.getString(key.getName())).orElse(null);
    }

    public static <T extends Comparable<T>> void put(ItemStack stack, Property<T> key, T value) {
        stack.getOrCreateTagElement("BlockStateTag").putString(key.getName(), key.getName(value));
    }

    public static BlockState apply(ItemStack stack, BlockState state) {
        for (var key : state.getProperties()) state = copy(stack, state, key);
        return state;
    }

    private static <T extends Comparable<T>> BlockState copy(ItemStack stack, BlockState state, Property<T> key) {
        T value = get(stack, key);
        return value == null ? state : state.setValue(key, value);
    }
}
