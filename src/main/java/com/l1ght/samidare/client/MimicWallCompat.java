package com.l1ght.samidare.client;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.WallBlock;

/** ModernFix's old dynamic load method is gone: let every XK mimic item declare the base wall dependency. */
final class MimicWallCompat {
    private static final String PREFIX="mimic/samidare/";
    static void register(ModelLoadingPlugin.Context context){
        var mods=FabricLoader.getInstance();
        if(!mods.isModLoaded("xkdeco")||!mods.isModLoaded("modernfix"))return;
        context.modifyItemModelBeforeBake().register((model,bake)->{
            var top=bake.itemId();
            if(top.getNamespace().equals("xkdeco") && top.getPath().startsWith(PREFIX)){
                var id=Identifier.fromNamespaceAndPath("samidare",top.getPath().substring(PREFIX.length()));
                if(BuiltInRegistries.BLOCK.getValue(id) instanceof WallBlock)
                    bake.bakingContext().blockModelBaker().getModel(id.withPrefix("block/"));
            }
            return model;
        });
    }
}
