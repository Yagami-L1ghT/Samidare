package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.client.sra.MultipartRule;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.renderer.block.dispatch.multipart.Selector;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** One rule per JSON selector, not one new predicate tree per possible state.
 * The selector belongs to one resource load. Never retain a model, sprite or
 * state-to-result map, and never share a multipart model's mutable bitset cache. */
@Mixin(Selector.class)
abstract class MultipartRuleMixin {
    @Unique private volatile Map.Entry<StateDefinition<Block, BlockState>, Predicate<BlockState>> samidare$compiledRule;

    @Inject(method = "instantiate", at = @At("HEAD"), cancellable = true, require = 0)
    private void samidare$reuseRule(StateDefinition<Block, BlockState> definition,
                                     CallbackInfoReturnable<Predicate<BlockState>> result) {
        var entry = samidare$compiledRule;
        if (entry != null && entry.getKey() == definition) result.setReturnValue(entry.getValue());
    }

    @Inject(method = "instantiate", at = @At("RETURN"), cancellable = true, require = 0)
    private void samidare$rememberRule(StateDefinition<Block, BlockState> definition,
                                        CallbackInfoReturnable<Predicate<BlockState>> result) {
        if (samidare$compiledRule != null || result.getReturnValue() == null) return;
        var id = BuiltInRegistries.BLOCK.getKey(definition.getOwner());
        if (id != null && Samidare.MOD_ID.equals(id.getNamespace())) {
            var rule = new MultipartRule(result.getReturnValue());
            samidare$compiledRule = Map.entry(definition, rule);
            result.setReturnValue(rule);
        }
    }
}
