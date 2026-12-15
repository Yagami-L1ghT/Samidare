package com.l1ght.samidare.client;

import com.google.common.collect.MapMaker;
import com.l1ght.samidare.block.FanBlock.RotorEntity;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.LongAdder;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;

/** The standard renderer remains registered even when Flywheel is present. Only an
 * actual, live instance can take ownership. No Flywheel classes in this API. */
final class RotorBatches {
    private RotorBatches() {}
    static final ConcurrentMap<RotorEntity, Object> active = new MapMaker().weakKeys().makeMap();
    static final boolean PROFILE = Boolean.getBoolean("samidare.audit.memory");
    static final LongAdder submitted = new LongAdder(), ordinary = new LongAdder();
    static volatile int threshold = Math.max(1, Integer.getInteger("samidare.sra.rotorThreshold", 32));
    static volatile boolean installed;

    static void install() {
        var mods = ModList.get();
        if (!mods.isLoaded("flywheel") || mods.isLoaded("iris") || mods.isLoaded("oculus")
                || Boolean.getBoolean("samidare.sra.noInstances")) return;
        try {
            installed = FlywheelRotors.install();
        } catch (LinkageError | RuntimeException unavailable) {
            com.mojang.logging.LogUtils.getLogger().warn("SRA: using standard rotor rendering", unavailable);
        }
    }

    static boolean owns(RotorEntity entity) {
        return installed && entity.getLevel() == Minecraft.getInstance().level && active.containsKey(entity);
    }

    static void fallback() { if (PROFILE) ordinary.increment(); }
}
