package com.l1ght.samidare.shrine;

import com.l1ght.samidare.shrine.EmaWallBlock;
import net.minecraft.world.phys.AABB;
import com.l1ght.samidare.registry.ShrineContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class EmaWallBlockEntity extends BlockEntity {
    @Override
    public AABB getRenderBoundingBox() {
        var pos = this.getBlockPos();
        var facing = this.getBlockState().getValue(EmaWallBlock.FACING);
        return new AABB(pos).minmax(new AABB(pos.relative(facing.getCounterClockWise(), 2).above(2)));
    }

    private static final int VALID_SLOTS = (1 << EmaWallBlock.SLOTS) - 1;
    private final NonNullList<ItemStack> items = NonNullList.withSize(EmaWallBlock.SLOTS, ItemStack.EMPTY);
    private int occupied;

    public EmaWallBlockEntity(BlockPos pos, BlockState state) {
        super(ShrineContent.EMA_WALL_BE.get(), pos, state);
    }

    public int occupied() { return occupied; }

    public ItemStack get(int slot) { return items.get(slot); }

    public void put(int slot, ItemStack item) {
        items.set(slot, item);
        occupied = item.isEmpty() ? occupied & ~(1 << slot) : occupied | 1 << slot;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public void dropContents() {
        if (level == null) return;
        for (int slot = 0; slot < items.size(); slot++) {
            ItemStack item = items.set(slot, ItemStack.EMPTY);
            Block.popResource(level, worldPosition, item);
        }
        occupied = 0;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        items.clear();
        ContainerHelper.loadAllItems(tag, items);
        occupied = 0;
        for (int slot = 0; slot < items.size(); slot++) {
            ItemStack item = items.get(slot);
            if (!item.is(ShrineContent.EMA.get()) || com.l1ght.samidare.shrine.ShrineItems.Wish.read(item) == null) {
                items.set(slot, ItemStack.EMPTY);
                continue;
            }
            item.setCount(1);
            occupied |= 1 << slot;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
    }

    @Override
    public CompoundTag getUpdateTag() {
        var tag = new CompoundTag();
        tag.putInt("Occupied", occupied);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        occupied = tag.getInt("Occupied") & VALID_SLOTS;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) {
        handleUpdateTag(packet.getTag());
    }
}
