package com.l1ght.samidare.board;

import com.l1ght.samidare.board.WritableSignBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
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
    @Override
    public AABB getRenderBoundingBox() {
        var pos = this.getBlockPos();
        var state = this.getBlockState();
        if (!(state.getBlock() instanceof WritableSignBlock block) || this.getLevel() == null)
            return new AABB(pos);
        if (block.run == WritableSignBlock.Run.NONE) {
            var front = state.getValue(HorizontalDirectionalBlock.FACING);
            return block.mountInset(this.getLevel(), pos, state) == 0 ? new AABB(pos)
                    : new AABB(pos).minmax(new AABB(pos.relative(front.getOpposite())));
        }
        return new AABB(pos).minmax(new AABB(pos.relative(block.forward(state), block.length(this.getLevel(), pos, state) - 1)));
    }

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

    boolean sameContent(WritableSignBlockEntity other) {
        return text.equals(other.text) && color == other.color && glowing == other.glowing && size == other.size;
    }

    void copyContent(WritableSignBlockEntity other) {
        if (sameContent(other)) return;
        text = other.text;
        color = other.color;
        glowing = other.glowing;
        size = other.size;
        update();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide && !text.isEmpty()
                && getBlockState().getBlock() instanceof WritableSignBlock sign && sign.run != WritableSignBlock.Run.NONE) {
            level.scheduleTick(worldPosition, sign, 1);
        }
    }
    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("text", text);
        tag.putInt("color", color);
        tag.putBoolean("glowing", glowing);
        tag.putFloat("size", size);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        text = SignTextPackets.clip(tag.getString("text"));
        color = tag.contains("color") ? tag.getInt("color") : Board.PALETTE[10];
        glowing = tag.getBoolean("glowing");
        size = tag.contains("size") ? net.minecraft.util.Mth.clamp(tag.getFloat("size"), .3f, 1f) : .8f;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
