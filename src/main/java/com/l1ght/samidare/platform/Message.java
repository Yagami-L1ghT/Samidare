package com.l1ght.samidare.platform;

import net.minecraft.resources.ResourceLocation;

public interface Message {
    record Type<T extends Message>(ResourceLocation id) {}
    Type<? extends Message> type();
}
