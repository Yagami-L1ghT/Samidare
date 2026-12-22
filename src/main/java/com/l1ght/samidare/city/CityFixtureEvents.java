package com.l1ght.samidare.city;

import com.l1ght.samidare.Samidare;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;

@EventBusSubscriber(modid = Samidare.MOD_ID)
public final class CityFixtureEvents {
    @SubscribeEvent
    public static void restDuringDay(CanContinueSleepingEvent event) {
        if (event.getProblem() == null || !event.getProblem().equals(
                net.minecraft.world.attribute.BedRule.CAN_SLEEP_WHEN_DARK.asProblem())) return;
        var entity = event.getEntity();
        entity.getSleepingPos().ifPresent(pos -> {
            var block = entity.level().getBlockState(pos).getBlock();
            if (block instanceof CityFixtureBlock fixture && fixture.spec().id().equals("hospital_nursing_bed")) {
                event.setContinueSleeping(true);
            }
        });
    }

    private CityFixtureEvents() {}
}
