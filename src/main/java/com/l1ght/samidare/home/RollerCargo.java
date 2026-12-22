package com.l1ght.samidare.home;

import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static com.l1ght.samidare.home.LinePorts.*;

/** One saved owner per moving stack, not a container or a ticking block per roller. */
public final class RollerCargo extends Entity {
    @Override public boolean hurtServer(net.minecraft.server.level.ServerLevel server, net.minecraft.world.damagesource.DamageSource damage, float amount) {
        if (!isInvulnerableToBase(damage)) markHurt();
        return false;
    }

    private static final EntityDataAccessor<ItemStack> LOAD = SynchedEntityData.defineId(RollerCargo.class, EntityDataSerializers.ITEM_STACK);
    public interface Drive {
        Step step(ServerLevel world, BlockPos cell);
        void trace(Level world, BlockPos cell, java.util.Map<BlockPos, Step> line);
        void invalidate(ServerLevel world);
        ItemStack offer(ServerLevel world, BlockPos belt, Direction travel, ItemStack stack);
    }
    public record Step(Direction from, Direction to, float speed, boolean first, boolean last) {}
    public static Drive drive;
    private BlockPos cell;
    private Direction entry;
    private float progress;
    private final net.minecraft.world.entity.InterpolationHandler interpolation = new net.minecraft.world.entity.InterpolationHandler(this, 2);

    public RollerCargo(EntityType<? extends RollerCargo> type, Level world) {
        super(type, world);
        noPhysics = true;
        setNoGravity(true);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(LOAD, ItemStack.EMPTY); }
    public ItemStack loadStack() { return entityData.get(LOAD); }
    public BlockPos support() { return cell; }
    @Override protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput storage261) {
        CompoundTag tag = new CompoundTag();
        if (cell == null || loadStack().isEmpty()) return;
        storage261.store("Cargo", ItemStack.CODEC, loadStack());
        tag.putLong("Cell", cell.asLong());
        tag.putInt("Entry", entry.get2DDataValue());
        tag.putFloat("Travel", progress);
        storage261.store(com.l1ght.samidare.platform.Storage261.MAP, tag);
    }
    @Override protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput storage261) {
        CompoundTag tag = storage261.read(com.mojang.serialization.MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
        cell = BlockPos.of(tag.getLongOr("Cell", 0L));
        entry = Direction.from2DDataValue(tag.getIntOr("Entry", 0));
        progress = Math.clamp(tag.getFloatOr("Travel", 0F), .001f, .999f);
        entityData.set(LOAD, storage261.read("Cargo", ItemStack.CODEC).orElse(ItemStack.EMPTY));
    }
    private static boolean occupied(ServerLevel world, BlockPos p) {
        return !world.getEntitiesOfClass(RollerCargo.class, new AABB(p), c -> p.equals(c.cell)).isEmpty();
    }
    public static ItemStack accept(ServerLevel world, BlockPos pos, Direction travel, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || drive == null || occupied(world,pos)) return stack;
        // An end belt can be reversed/replaced after another cargo tick in the same game tick.
        // Recheck the route at the ownership boundary, not just when a block is placed.
        if (!simulate) drive.invalidate(world);
        var step = drive.step(world,pos);
        if (step == null || !step.first || step.from != travel.getOpposite()) return stack;
        if (simulate) return ItemStack.EMPTY;
        var cargo = new RollerCargo(SamidareContent.ROLLER_CARGO.get(),world);
        cargo.entityData.set(LOAD, stack.copy());
        cargo.cell = pos.immutable();
        cargo.entry = step.from;
        cargo.progress = .005f;
        cargo.place(step);
        return world.addFreshEntity(cargo) ? ItemStack.EMPTY : stack;
    }
    private void place(Step step) { setPos(point(cell, entry, step.to, progress, step.first,step.last)); }
    @Override public net.minecraft.world.entity.InterpolationHandler getInterpolation() { return interpolation; }
    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world)) {
            interpolation.interpolate();
            return;
        }
        if (cell == null || loadStack().isEmpty()) { discard(); return; }
        var current = read(world,cell);
        if (current == null || !world.isPositionEntityTicking(cell)) return;
        if (drive == null || !ROLLER.equals(id(current))) {
            var drop = new ItemEntity(world,getX(),getY()+.1,getZ(),loadStack().copy());
            drop.setDefaultPickUpDelay();
            if (world.addFreshEntity(drop)) discard();
            return;
        }
        var step = drive.step(world,cell);
        if (step == null) return;
        if (entry != step.from) {
            progress = entry == step.to ? 1 - progress : .5f;
            entry = step.from;
        }
        float length = entry == step.to.getOpposite() ? 1 : (float)Math.PI / 4;
        float target = progress + step.speed / length;
        var next = cell.relative(step.to);
        // Keep a queue on the rollers, not a pile on the last edge.
        if (!step.last && target > .5f && occupied(world,next)) target = Math.max(progress,.5f);
        if (target < 1) { progress = target; place(step); return; }
        if (step.last) {
            var rest = drive.offer(world,next,step.to,loadStack().copy());
            if (rest.isEmpty()) { discard(); return; }
            if (!ItemStack.matches(rest,loadStack())) entityData.set(LOAD,rest.copy());
            progress = .995f;
            place(step);
            return;
        }
        var following = drive.step(world,next);
        if (following == null || following.from != step.to.getOpposite()) return;
        cell = next;
        entry = following.from;
        progress = Math.clamp((target - 1) * length * (entry == following.to.getOpposite() ? 1 : 4f/(float)Math.PI), .002f, .998f);
        place(following);
    }
}
