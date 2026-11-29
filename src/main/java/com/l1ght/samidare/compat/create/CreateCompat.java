package com.l1ght.samidare.compat.create;

import com.l1ght.samidare.registry.SamidareContent;
import com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.DoorMovingInteraction;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.decoration.slidingDoor.SlidingDoorMovementBehaviour;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

public final class CreateCompat {
    private CreateCompat() {
    }

    public static void init(IEventBus modBus) {
        SamidareBogey.init(modBus);
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(() -> {
            for (var door : SamidareContent.TRAM_DOORS) {
                Block block = door.get();
                MovementBehaviour.REGISTRY.register(block, new SlidingDoorMovementBehaviour());
                MovingInteractionBehaviour.REGISTRY.register(block, new DoorMovingInteraction());
            }
        }));
    }

    public static boolean isTrack(BlockState state) {
        return state.getBlock() instanceof TrackBlock;
    }

    public static Direction.Axis trackAxis(BlockState state) {
        TrackShape shape = state.getValue(TrackBlock.SHAPE);
        return shape == TrackShape.ZO ? Direction.Axis.Z : shape == TrackShape.XO ? Direction.Axis.X : null;
    }

    public static void glueTrain(Level level, AABB bounds) {
        level.addFreshEntity(new SuperGlueEntity(level, bounds));
    }

    public static Block bench(BlockBehaviour.Properties properties, double[]... boxes) {
        return new TramBench(properties, boxes);
    }
}
