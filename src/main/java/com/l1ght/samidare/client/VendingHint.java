package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.registry.ShrineContent;
import com.l1ght.samidare.vending.DrinkVendingBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class VendingHint {
    @SubscribeEvent
    public static void price(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null || mc.options.hideGui || mc.player.isSpectator()
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !mc.player.isHolding(ShrineContent.COIN.get()) || mc.player.isShiftKeyDown()) return;
        var state = mc.level.getBlockState(hit.getBlockPos());
        if (!(state.getBlock() instanceof DrinkVendingBlock machine)) return;
        var drink = machine.button(state, hit);
        if (drink == null) return;
        var g = event.getGuiGraphics();
        g.drawCenteredString(mc.font, DrinkVendingBlock.price(drink), g.guiWidth() / 2, g.guiHeight() / 2 + 15, 0xfff4db);
    }
}
