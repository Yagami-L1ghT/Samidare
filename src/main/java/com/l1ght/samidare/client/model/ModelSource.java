package com.l1ght.samidare.client.model;

import com.google.gson.JsonObject;
import net.minecraft.client.renderer.block.model.BlockModel;

public interface ModelSource {
    void samidare$setJson(JsonObject source);
    JsonObject samidare$json();
    BlockModel samidare$parent();
}
