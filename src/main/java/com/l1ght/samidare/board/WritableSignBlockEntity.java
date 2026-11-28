package com.l1ght.samidare.board;

import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class WritableSignBlockEntity extends BlockEntity {
    public String text = "";
    public int color = Board.PALETTE[10];
    public boolean glowing;
    public float size = .8f;

    public WritableSignBlockEntity(BlockPos pos, BlockState state) {
        super(SamidareContent.WRITABLE_SIGN_BE.get(), pos, state);
    }

    public void update() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("text", text);
        tag.putInt("color", color);
        tag.putBoolean("glowing", glowing);
        tag.putFloat("size", size);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        text = SignTextPackets.clip(tag.getString("text"));
        color = tag.contains("color") ? tag.getInt("color") : Board.PALETTE[10];
        glowing = tag.getBoolean("glowing");
        size = tag.contains("size") ? Math.clamp(tag.getFloat("size"), .3f, 1f) : .8f;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
