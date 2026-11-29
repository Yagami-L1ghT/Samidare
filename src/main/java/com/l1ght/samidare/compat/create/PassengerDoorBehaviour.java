package com.l1ght.samidare.compat.create;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.behaviour.DoorMovingInteraction;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.decoration.slidingDoor.SlidingDoorMovementBehaviour;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.Train;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

final class PassengerDoorBehaviour extends SlidingDoorMovementBehaviour {
    @Override
    protected boolean shouldOpen(MovementContext context) {
        if (context.contraption.entity instanceof CarriageContraptionEntity carriage) {
            Train train = trainOf(carriage);
            if (train == null || train.speed != 0 || train.getCurrentStation() == null) {
                context.temporaryData = null;
                return false;
            }
        }
        return super.shouldOpen(context);
    }

    @Override
    protected boolean shouldUpdate(MovementContext context, boolean open) {
        if (super.shouldUpdate(context, open)) return true;
        Train train = trainOf(context.contraption.entity);
        return train != null && train.speed != 0;
    }

    private static Train trainOf(AbstractContraptionEntity entity) {
        if (entity instanceof CarriageContraptionEntity carriage && carriage.getCarriage() != null) {
            return carriage.getCarriage().train;
        }
        return null;
    }

    static final class Interaction extends DoorMovingInteraction {
        @Override
        public boolean handlePlayerInteraction(Player player, InteractionHand hand, BlockPos localPos,
                                               AbstractContraptionEntity entity) {
            Train train = trainOf(entity);
            if (train != null && train.speed != 0) return true;
            return super.handlePlayerInteraction(player, hand, localPos, entity);
        }
    }
}
