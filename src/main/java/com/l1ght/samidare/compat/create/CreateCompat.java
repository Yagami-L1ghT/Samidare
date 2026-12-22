package com.l1ght.samidare.compat.create;

import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.registry.ShinkansenKit;
import com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.DoorMovingInteraction;
import com.simibubi.create.content.contraptions.actors.trainControls.ControlsInteractionBehaviour;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

public final class CreateCompat {
    private CreateCompat() {
    }

    public static void init(IEventBus modBus) {
        SamidareBogey.init(modBus);
        RollerBridge.install();
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) CabConsoleMovement.loadModels();
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            var controls = new ControlsInteractionBehaviour();
            var movement = new CabConsoleMovement();
            for (String[] console : ShinkansenKit.CONSOLE_NAMES) {
                Block block = SamidareContent.BLOCKS_BY_ID.get(console[0]).get();
                MovingInteractionBehaviour.REGISTRY.register(block, controls);
                MovementBehaviour.REGISTRY.register(block, movement);
            }
            var passengerDoor = new PassengerDoorBehaviour();
            var passengerInteraction = new PassengerDoorBehaviour.Interaction();
            var cabInteraction = new DoorMovingInteraction();
            for (var door : SamidareContent.TRAM_DOORS) {
                Block block = door.get();
                if (door.getId().getPath().endsWith("_cab_door")) {
                    MovingInteractionBehaviour.REGISTRY.register(block, cabInteraction);
                } else {
                    MovementBehaviour.REGISTRY.register(block, passengerDoor);
                    MovingInteractionBehaviour.REGISTRY.register(block, passengerInteraction);
                }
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

    public static void glueTrain(Level level, AABB bounds, Direction.Axis axis) {
        boolean alongX = axis == Direction.Axis.X;
        double end = bounds.max(axis);
        for (double start = bounds.min(axis); start < end; start += 15) {
            double limit = Math.min(start + 16, end);
            var section = alongX
                    ? new AABB(start, bounds.minY, bounds.minZ, limit, bounds.maxY, bounds.maxZ)
                    : new AABB(bounds.minX, bounds.minY, start, bounds.maxX, bounds.maxY, limit);
            level.addFreshEntity(new SuperGlueEntity(level, section));
            if (limit == end) break;
        }
    }

    public static void initializeBogeyStyle(Level level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof SamidareBogey.Low) SamidareBogey.applyStyle(level, pos);
    }

    public static void refreshBogeyStyles(Level level, LevelChunk chunk) {
        for (BlockPos pos : chunk.getBlockEntitiesPos()) {
            initializeBogeyStyle(level, pos, chunk.getBlockState(pos));
        }
    }

    public static Block bench(BlockBehaviour.Properties properties, boolean driver, double[]... boxes) {
        return new TramBench(properties, driver, boxes);
    }
}
