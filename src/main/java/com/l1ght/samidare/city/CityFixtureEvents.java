package com.l1ght.samidare.city;

import com.l1ght.samidare.block.FurnitureBedBlock;
import com.l1ght.samidare.home.HomeBlock;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;

public final class CityFixtureEvents {
    private CityFixtureEvents() {}

    public static boolean nursing(BlockState state) {
        return state.getBlock() instanceof CityFixtureBlock block && block.isNursingBed(state);
    }

    public static void register() {
        EntitySleepEvents.ALLOW_BED.register((entity, pos, state, vanilla) ->
                state.getBlock() instanceof FurnitureBedBlock || nursing(state)
                        || state.getBlock() instanceof HomeBlock bed && bed.isBed(state,entity.level(),pos,entity) ? InteractionResult.SUCCESS : InteractionResult.PASS);
        EntitySleepEvents.ALLOW_SLEEP_TIME.register((player, pos, vanilla) ->
                nursing(player.level().getBlockState(pos)) ? InteractionResult.SUCCESS : InteractionResult.PASS);
        EntitySleepEvents.MODIFY_SLEEPING_DIRECTION.register((entity, pos, facing) -> {
            var state = entity.level().getBlockState(pos);
            if (nursing(state)) return state.getValue(CityFixtureBlock.FACING).getOpposite();
            if (state.getBlock() instanceof FurnitureBedBlock) return state.getValue(FurnitureBedBlock.FACING);
            if (state.getBlock() instanceof HomeBlock bed && bed.isBed(state,entity.level(),pos,entity))
                return bed.getBedDirection(state,entity.level(),pos);
            return facing;
        });
        EntitySleepEvents.SET_BED_OCCUPATION_STATE.register((entity, pos, state, occupied) -> {
            if (state.getBlock() instanceof FurnitureBedBlock bed) {
                bed.setBedOccupied(state, entity.level(), pos, entity, occupied);
                return true;
            }
            if (state.getBlock() instanceof HomeBlock bed && bed.isBed(state,entity.level(),pos,entity)) {
                bed.setBedOccupied(state,entity.level(),pos,entity,occupied);
                return true;
            }
            return nursing(state);
        });
    }
}
