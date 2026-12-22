package com.l1ght.samidare.client.mixin;

import com.l1ght.samidare.client.SceneModels;
import com.l1ght.samidare.client.model.*;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.block.dispatch.*;
import net.minecraft.client.resources.model.*;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SimpleModelWrapper.class)
abstract class BlockModelMixin {
    @ModifyReturnValue(method="bake",at=@At("RETURN"))
    private static BlockStateModelPart samidare$bake(BlockStateModelPart part,ModelBaker baker,Identifier id,ModelState state){
        if(!id.getNamespace().equals("samidare"))return part;
        var source=baker.getModel(id);
        var base=new Vanilla261(new SingleVariant(part),source.getTopTransforms(),source.getTopGuiLight().lightLikeBlock());
        var model=SceneModels.bake(source,baker,m->baker.materials().get(m,source).sprite(),state,base);
        return model==null?part:new Terrain261.Part(model,null,42L,part.materialFlags() | net.minecraft.client.resources.model.geometry.BakedQuad.FLAG_TRANSLUCENT);
    }
}
