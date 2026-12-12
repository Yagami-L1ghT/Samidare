package com.l1ght.samidare.compat.create.mixin;

import java.util.List;
import java.util.Set;
import net.minecraftforge.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class CreateMixinPlugin implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String targetClass, String mixinClass) {
        var mods = FMLLoader.getLoadingModList();
        return mods != null && mods.getModFileById("create") != null;
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClass, ClassNode target, String mixinClass, IMixinInfo mixin) {}
    @Override public void postApply(String targetClass, ClassNode target, String mixinClass, IMixinInfo mixin) {}
}
