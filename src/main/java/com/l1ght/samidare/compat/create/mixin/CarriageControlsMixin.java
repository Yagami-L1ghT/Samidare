package com.l1ght.samidare.compat.create.mixin;

import com.l1ght.samidare.block.CabConsoleBlock;
import com.simibubi.create.content.trains.entity.CarriageContraption;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CarriageContraption.class, remap = false)
abstract class CarriageControlsMixin {
    @ModifyArg(method = {"capture", "inControl"}, at = @At(value = "INVOKE",
            target = "Lcom/tterrag/registrate/util/entry/BlockEntry;has(Lnet/minecraft/world/level/block/state/BlockState;)Z"),
            require = 2)
    private BlockState samidare$recognizeCabConsole(BlockState state) {
        // Change only the identity comparison. Create reads the real facing and captures the real block.
        return state.getBlock() instanceof CabConsoleBlock
                ? BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "controls")).defaultBlockState()
                : state;
    }

    @Inject(method = "capture", at = @At("RETURN"), cancellable = true)
    private void samidare$captureCabConsole(Level level, BlockPos pos,
            CallbackInfoReturnable<Pair<StructureBlockInfo, BlockEntity>> result) {
        var captured = result.getReturnValue();
        var info = captured.getLeft();
        if (info.state().getBlock() instanceof CabConsoleBlock) {
            var moving = info.state().setValue(CabConsoleBlock.ASSEMBLED, true);
            result.setReturnValue(Pair.of(new StructureBlockInfo(info.pos(), moving, info.nbt()), captured.getRight()));
        }
    }
}
