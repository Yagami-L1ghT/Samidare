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

public class WritableSignBlockEntity extends BlockEntity implements com.l1ght.samidare.platform.LoadAware {
    public String text = "";
    public BoardStyle style = BoardStyle.DEFAULT;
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

    boolean sameContent(WritableSignBlockEntity other) {
        return text.equals(other.text) && color == other.color && glowing == other.glowing && size == other.size && style.equals(other.style);
    }

    void copyContent(WritableSignBlockEntity other) {
        if (sameContent(other)) return;
        text = other.text;
        color = other.color;
        glowing = other.glowing;
        size = other.size;
        style = other.style;
        update();
    }

    @Override
    public void onLoad() {
        if (level != null && !level.isClientSide() && !text.isEmpty()
                && getBlockState().getBlock() instanceof WritableSignBlock sign && sign.run != WritableSignBlock.Run.NONE) {
            level.scheduleTick(worldPosition, sign, 1);
        }
    }
    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput io261) {
        super.saveAdditional(io261);
        var tag = new CompoundTag();
        try {
        tag.putString("text", text);
        tag.putInt("color", color);
        tag.putBoolean("glowing", glowing);
        tag.putFloat("size", size);
        style.save(tag);
    } finally { io261.store(com.l1ght.samidare.platform.Storage261.MAP, tag); }
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput io261) {
        super.loadAdditional(io261);
        var tag = io261.read(com.l1ght.samidare.platform.Storage261.MAP).orElseGet(CompoundTag::new);
        text = SignTextPackets.clip(tag.getStringOr("text", ""));
        color = tag.contains("color") ? tag.getIntOr("color", 0) : Board.PALETTE[10];
        glowing = tag.getBooleanOr("glowing", false);
        size = BoardStyle.size(tag, .8f);
        style = BoardStyle.load(tag);
        if (getBlockState().getBlock() instanceof MenuNorenBlock curtain) {
            if (!MenuNorenBlock.valid(text)) text = "";
            color = curtain.ink;
            glowing = false;
            size = 1;
            style = BoardStyle.DEFAULT.typeface(style.typeface());
        }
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
