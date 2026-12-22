package com.l1ght.samidare.compat.create.mixin;

import com.l1ght.samidare.compat.create.RollerBridge;
import com.l1ght.samidare.home.LinePorts;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.*;
import com.simibubi.create.foundation.blockEntity.behaviour.*;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

/** Only intercept Create's end-of-belt lookup. Funnels, depots and other add-ons keep priority. */
@Mixin(value = BeltInventory.class, remap = false)
abstract class RollerInventoryMixin implements RollerBridge.Commit {
    @Shadow @Final private BeltBlockEntity belt;
    @Shadow @Final private List<TransportedItemStack> toInsert;
    @Shadow private void insert(TransportedItemStack item) { throw new AssertionError(); }

    @WrapOperation(method = {"resolveEnding", "tick"}, require = 2, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/BlockEntityBehaviour;get(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lcom/simibubi/create/foundation/blockEntity/behaviour/BehaviourType;)Lcom/simibubi/create/foundation/blockEntity/behaviour/BlockEntityBehaviour;"))
    private BlockEntityBehaviour samidare$end(BlockGetter world, BlockPos p, BehaviourType<?> type, Operation<BlockEntityBehaviour> original) {
        if (type != DirectBeltInputBehaviour.TYPE) return original.call(world,p,type);
        boolean unloaded = world instanceof ServerLevel && LinePorts.read(world,p) == null;
        var existing = unloaded ? null : original.call(world,p,type);
        return existing != null ? existing : RollerBridge.receiver(belt,p);
    }
    @Override public int samidare$pending() { return toInsert.size(); }
    @Override public boolean samidare$commit(int mark) {
        if (toInsert.size() != mark+1) return false;
        insert(toInsert.remove(mark));
        return true;
    }
}
