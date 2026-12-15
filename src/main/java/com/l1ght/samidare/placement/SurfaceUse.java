package com.l1ght.samidare.placement;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
public record SurfaceUse(Player getEntity, InteractionHand getHand, BlockHitResult getHitVec) {
    public net.minecraft.world.item.ItemStack getItemStack(){return getEntity.getItemInHand(getHand);}
    public net.minecraft.core.BlockPos getPos(){return getHitVec.getBlockPos();}
    public net.minecraft.core.Direction getFace(){return getHitVec.getDirection();}
    public net.minecraft.world.level.Level getLevel(){return getEntity.level();}
}
