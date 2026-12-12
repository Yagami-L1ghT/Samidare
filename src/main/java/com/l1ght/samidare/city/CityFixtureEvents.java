package com.l1ght.samidare.city;

import com.l1ght.samidare.Samidare;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.entity.player.SleepingTimeCheckEvent;

@EventBusSubscriber(modid = Samidare.MOD_ID)
public final class CityFixtureEvents {
    @SubscribeEvent
    public static void restDuringDay(SleepingTimeCheckEvent event) {
        var entity = event.getEntity();
        event.getSleepingLocation().ifPresent(pos -> {
            var block = entity.level().getBlockState(pos).getBlock();
            if (block instanceof CityFixtureBlock fixture && fixture.spec().id().equals("hospital_nursing_bed")) {
                event.setResult(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
            }
        });
    }

    private CityFixtureEvents() {}
}
