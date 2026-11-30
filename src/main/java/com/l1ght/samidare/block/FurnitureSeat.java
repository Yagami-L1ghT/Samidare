package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FurnitureSeat extends Entity {
    private BlockPos support;
    private Block furniture;

    public FurnitureSeat(EntityType<? extends FurnitureSeat> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static InteractionResult sit(Level level, BlockPos pos, Player player, Direction facing,
            double height, double z) {
        return sit(level, pos, player, facing, height, z, 0);
    }

    public static InteractionResult sit(Level level, BlockPos pos, Player player, Direction facing,
            double height, double z, double lateral) {
        if (player.isPassenger() || player.isSpectator()) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            Vec3 location = Vec3.atBottomCenterOf(pos)
                    .add(-facing.getStepX() * (z - .5), height, -facing.getStepZ() * (z - .5))
                    .add(facing.getClockWise().getStepX() * lateral, 0,
                            facing.getClockWise().getStepZ() * lateral);
            boolean occupied = !server.getEntitiesOfClass(FurnitureSeat.class, new AABB(pos).inflate(1, 0, 1),
                    seat -> pos.equals(seat.support)).isEmpty();
            AABB body = player.getBoundingBox().move(location.subtract(player.position())).move(0, -.6, 0);
            body = body.setMinY(Math.max(body.minY, pos.getY() + 1));
            Block support = level.getBlockState(pos).getBlock();
            boolean blocked = body.minY < body.maxY && (CabSeat.isDriverSeat(support)
                    ? !CabSeat.hasHeadroom(level, pos, body) : !level.noCollision(player, body));
            if (occupied || blocked) {
                return InteractionResult.FAIL;
            }
            FurnitureSeat seat = new FurnitureSeat(SamidareContent.FURNITURE_SEAT.get(), server);
            seat.support = pos.immutable();
            seat.furniture = support;
            seat.setPos(location);
            seat.setYRot(facing.toYRot());
            if (!server.addFreshEntity(seat) || !player.startRiding(seat, true)) {
                seat.discard();
                return InteractionResult.FAIL;
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (getPassengers().isEmpty() || support == null
                || !level().getBlockState(support).is(furniture))) discard();
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return Vec3.ZERO;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        if (support != null) {
            if (furniture != null && CabSeat.isDriverSeat(furniture)) {
                var state = level().getBlockState(support);
                if (state.is(furniture)) {
                    Vec3 exit = CabSeat.findExit(level(), passenger, support, state, point -> true);
                    if (exit != null) return exit;
                }
            }
            Direction front = Direction.fromYRot(getYRot());
            for (Direction side : new Direction[]{front, front.getClockWise(), front.getCounterClockWise(), front.getOpposite()}) {
                Vec3 position = Vec3.atBottomCenterOf(support.relative(side));
                if (level().noCollision(passenger, passenger.getBoundingBox().move(position.subtract(passenger.position())))) {
                    return position;
                }
            }
            return Vec3.atBottomCenterOf(support.above());
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
