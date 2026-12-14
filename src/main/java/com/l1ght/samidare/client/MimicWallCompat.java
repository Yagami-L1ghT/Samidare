package com.l1ght.samidare.client;

import com.mojang.logging.LogUtils;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.WallBlock;

/** XK reads its base wall from the unbaked model map. ModernFix populates that map lazily. */
final class MimicWallCompat {
    private static final String PREFIX = "mimic/samidare/";

    static void register(ModelLoadingPlugin.Context context) {
        var mods = FabricLoader.getInstance();
        if (!mods.isModLoaded("xkdeco") || !mods.isModLoaded("modernfix")) return;
        try {
            // This public method exists only when ModernFix dynamic resources is active.
            var load = MethodHandles.publicLookup().findVirtual(ModelBakery.class, "mfix$loadUnbakedModelDynamic",
                    MethodType.methodType(UnbakedModel.class, ModelResourceLocation.class));
            context.modifyModelBeforeBake().register((model, bake) -> {
                var top = bake.topLevelId();
                if (top == null || !top.variant().equals("inventory") || !top.id().getNamespace().equals("xkdeco")) return model;
                var path = top.id().getPath();
                if (!path.startsWith(PREFIX)) return model;
                var id = ResourceLocation.fromNamespaceAndPath("samidare", path.substring(PREFIX.length()));
                if (BuiltInRegistries.BLOCK.get(id) instanceof WallBlock wall) {
                    try {
                        load.invoke(bake.loader(), BlockModelShaper.stateToModelLocation(wall.defaultBlockState()));
                    } catch (Throwable failure) {
                        if (failure instanceof Error error) throw error;
                        LogUtils.getLogger().warn("Could not load the base wall for {}", top, failure);
                    }
                }
                return model;
            });
        } catch (NoSuchMethodException | IllegalAccessException ignored) {
            // No dynamic model API. Normal top-level model lookup is sufficient.
        }
    }
}
