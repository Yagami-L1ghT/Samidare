package com.l1ght.samidare.client.mixin;

import com.google.gson.JsonObject;
import com.l1ght.samidare.client.model.ModelSource;
import net.minecraft.client.resources.model.cuboid.CuboidModel;
import org.spongepowered.asm.mixin.*;

@Mixin(CuboidModel.class)
abstract class ModelJsonMixin implements ModelSource {
    @Unique private JsonObject samidare$source;
    @Override public JsonObject samidare$json(){return samidare$source;}
    @Override public void samidare$setJson(JsonObject json){samidare$source=json;}
}
