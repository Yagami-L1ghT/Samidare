package com.l1ght.samidare.platform;

import com.mojang.serialization.MapCodec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

public final class Storage261 {
    public static final MapCodec<CompoundTag> MAP = MapCodec.assumeMapUnsafe(CompoundTag.CODEC);
    public static boolean has(CompoundTag tag, String key, int id) {
        Tag value = tag.get(key);
        return value != null && value.getId() == id;
    }
}
