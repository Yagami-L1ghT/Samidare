package com.l1ght.samidare.compat.create;

import com.l1ght.samidare.registry.SamidareContent;
import com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.DoorMovingInteraction;
import com.simibubi.create.content.decoration.slidingDoor.SlidingDoorMovementBehaviour;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

public final class CreateCompat {
    private CreateCompat() {
    }

    public static void init(IEventBus modBus) {
        SamidareBogey.init(modBus);
        TrainPlacer.init();
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(() -> {
            for (var door : SamidareContent.TRAM_DOORS) {
                Block block = door.get();
                MovementBehaviour.REGISTRY.register(block, new SlidingDoorMovementBehaviour());
                MovingInteractionBehaviour.REGISTRY.register(block, new DoorMovingInteraction());
            }
        }));
    }

    public static Block bench(BlockBehaviour.Properties properties, double[]... boxes) {
        return new TramBench(properties, boxes);
    }
}
