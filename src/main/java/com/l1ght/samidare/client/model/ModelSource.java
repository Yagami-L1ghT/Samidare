package com.l1ght.samidare.client.model;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.renderer.block.model.BlockModel;

public interface ModelSource {
    // Older resource packs still use the unprefixed names. Never mutate shared JSON.
    static JsonElement loader(JsonObject json) {
        return json.has("samidare:loader") ? json.get("samidare:loader") : json.get("loader");
    }

    static JsonElement renderType(JsonObject json) {
        return json.has("samidare:render_type") ? json.get("samidare:render_type") : json.get("render_type");
    }

    static JsonElement transform(JsonObject json) {
        return json.has("samidare:transform") ? json.get("samidare:transform") : json.get("transform");
    }

    void samidare$setJson(JsonObject source);
    JsonObject samidare$json();
    BlockModel samidare$parent();
}
