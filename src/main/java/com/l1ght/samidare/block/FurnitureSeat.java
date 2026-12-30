package com.l1ght.samidare.block;

import com.l1ght.samidare.city.CityFixtureBlock;
import com.l1ght.samidare.city.CityFixtureEntity;
import com.l1ght.samidare.city.CityFixtureSeats;
import com.l1ght.samidare.registry.SamidareContent;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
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
    @Override public boolean hurtServer(net.minecraft.server.level.ServerLevel server, net.minecraft.world.damagesource.DamageSource damage, float amount) {
        if (!isInvulnerableToBase(damage)) markHurt();
        return false;
    }

    private static final EntityDataAccessor<Optional<BlockPos>> CITY_SUPPORT =
            SynchedEntityData.defineId(FurnitureSeat.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Integer> CITY_SLOT =
            SynchedEntityData.defineId(FurnitureSeat.class, EntityDataSerializers.INT);
    private BlockPos support;
    private Block furniture;
    private int slot = -1;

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
                    seat -> pos.equals(seat.support) && seat.slot == -1 && seat.isVehicle()).isEmpty();
            AABB body = player.getBoundingBox().move(location.subtract(player.position())).move(0, -.6, 0);
            body = body.setMinY(Math.max(body.minY, pos.getY() + 1));
            Block support = level.getBlockState(pos).getBlock();
            boolean blocked = body.minY < body.maxY && (CabSeat.isDriverSeat(support)
                    ? !CabSeat.hasHeadroom(level, pos, body) : !level.noCollision(player, body));
            if (occupied || blocked) {
                return InteractionResult.FAIL;
            }
            if (!mount(server, pos, player, facing, location, support, -1)) return InteractionResult.FAIL;
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    public static InteractionResult sitAt(Level level, BlockPos support, Player player, Direction facing, int slot, Vec3 location) {
        if (player.isPassenger() || player.isSpectator()) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            boolean occupied = !server.getEntitiesOfClass(FurnitureSeat.class, new AABB(support).inflate(4,2,4),
                    seat -> support.equals(seat.support) && seat.slot == slot && seat.isVehicle()).isEmpty();
            // Leave room for the seated rider's torso. The seat and low upholstery lie below this box.
            var body = new AABB(location.x - .22, location.y + .23, location.z - .22,
                    location.x + .22, location.y + 1.25, location.z + .22);
            if (occupied || !(level.getBlockState(support).getBlock() instanceof Trueno
                    ? Trueno.clearSeat(level, support, body) : level.noCollision(player, body))) return InteractionResult.FAIL;
            Block block = level.getBlockState(support).getBlock();
            if (!mount(server, support, player, facing, location, block, slot)) return InteractionResult.FAIL;
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    private static boolean mount(ServerLevel level, BlockPos pos, Player player, Direction facing, Vec3 location, Block support, int slot) {
        FurnitureSeat seat = new FurnitureSeat(SamidareContent.FURNITURE_SEAT.get(), level);
        seat.support = pos.immutable();
        seat.furniture = support;
        seat.slot = slot;
        if (slot >= 0) {
            seat.entityData.set(CITY_SUPPORT, Optional.of(seat.support));
            seat.entityData.set(CITY_SLOT, slot);
        }
        seat.setPos(location);
        boolean diagonal = support instanceof ParkedTwoWheeler && level.getBlockState(pos).getValue(ParkedTwoWheeler.CELL) >= 2;
        seat.setYRot(facing.toYRot() + (diagonal ? 45 : 0));
        if (!level.addFreshEntity(seat) || !player.startRiding(seat, true, false)) {
            seat.discard();
            return false;
        }
        seat.setOccupied(true);
        return true;
    }

    private void setOccupied(boolean occupied) {
        if (slot < 0 || level().isClientSide() || support == null || !(furniture instanceof CityFixtureBlock block)) return;
        var state = level().getBlockState(support);
        var data = state.is(block) ? block.data(level(), support, state) : null;
        if (data != null) data.seat(slot, occupied);
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (isVehicle()) return;
        if (!level().isClientSide()) {
            setOccupied(false);
        } else {
            var anchor = entityData.get(CITY_SUPPORT).orElse(null);
            if (anchor != null && level().hasChunkAt(anchor) && level().getBlockEntity(anchor) instanceof CityFixtureEntity data) {
                data.trackClientMount(entityData.get(CITY_SLOT), this);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) interpolation.interpolate();
        if (!level().isClientSide() && (getPassengers().isEmpty() || support == null || !level().getBlockState(support).is(furniture))) {
            discard();
            return;
        }
        var anchor = entityData.get(CITY_SUPPORT).orElse(null);
        var state = anchor == null ? null : level().getBlockState(anchor);
        if (state == null || !(state.getBlock() instanceof CityFixtureBlock block)) return;
        if (!level().isClientSide() && !block.isComplete(level(), state, anchor)) {
            discard();
            return;
        }
        int index = entityData.get(CITY_SLOT);
        if (index < 0) return;
        var data = block.data(level(), anchor, state);
        if (level().isClientSide() && isVehicle() && data != null) data.trackClientMount(index, this);
        int mask = data == null ? 0 : data.seats();
        // The mount knows its own rider even while the anchor is being reconstructed.
        if (isVehicle()) mask |= 1 << index;
        setPos(CityFixtureSeats.position(block, anchor, state, index, mask, level().getGameTime()));
    }

    private final net.minecraft.world.entity.InterpolationHandler interpolation = new net.minecraft.world.entity.InterpolationHandler(this, 1) {
        @Override public void interpolateTo(Vec3 destination, float yaw, float pitch) {
            var anchor = entityData.get(CITY_SUPPORT).orElse(null);
            if (anchor != null && level().getBlockState(anchor).getBlock() instanceof CityFixtureBlock) return;
            super.interpolateTo(destination, yaw, pitch);
        }
    };
    @Override public net.minecraft.world.entity.InterpolationHandler getInterpolation() { return interpolation; }

    @Override
    protected void positionRider(Entity passenger, MoveFunction callback) {
        super.positionRider(passenger, callback);
        if (entityData.get(CITY_SLOT) >= 0 && passenger instanceof LivingEntity rider) {
            rider.setYBodyRot(getYRot());
            rider.yBodyRotO = getYRot();
        }
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        // The mount origin is the seat surface. Subtracting the rider's normal vehicle attachment
        // puts the seated player model's hips on that surface.
        return Vec3.ZERO;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        if (support != null) {
            if (furniture instanceof Trueno || furniture instanceof ParkedTwoWheeler) {
                Direction front = Direction.fromYRot(getYRot());
                Direction side = (slot & 1) == 0 ? front.getCounterClockWise() : front.getClockWise();
                for (int distance : new int[]{1, 2}) {
                    var at = support.relative(side, distance);
                    if (!level().hasChunkAt(at)) continue;
                    Vec3 exit = Vec3.atBottomCenterOf(at);
                    if (level().getBlockState(at.below()).isFaceSturdy(level(), at.below(), Direction.UP)
                            && level().noCollision(passenger, passenger.getDimensions(passenger.getPose()).makeBoundingBox(exit))) return exit;
                }
            }
            if (slot >= 0 && furniture instanceof CityFixtureBlock block) {
                BlockPos root = support;
                var state = level().getBlockState(root);
                if (state.is(block)) {
                    Vec3 exit = CityFixtureSeats.findExit(level(), block, root, state, passenger);
                    if (exit != null) return exit;
                }
            }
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
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CITY_SUPPORT, Optional.empty());
        builder.define(CITY_SLOT, -1);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput storage261) {}

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput storage261) {}
}
