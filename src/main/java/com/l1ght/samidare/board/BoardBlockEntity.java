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

public class BoardBlockEntity extends BlockEntity implements com.l1ght.samidare.platform.LoadAware {
    public String text = "";
    public int color = Board.PALETTE[0];
    public boolean bg = true;
    public boolean glowing;
    public float size = 0.8f;
    public int span = 1;
    public int w = 1, h = 1;

    public BoardBlockEntity(BlockPos pos, BlockState state) {
        super(SamidareContent.BOARD_BE.get(), pos, state);
    }

    public void update() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    public void onLoad() {
        if (level != null && !level.isClientSide && getBlockState().getBlock() instanceof StationSignBlock station) {
            level.scheduleTick(worldPosition, station, 1);
        }
        if (level != null && !level.isClientSide && getBlockState().getBlock() instanceof BoardBlock panel
                && (w * h > 1 || panel.kind == Board.Kind.SIGN && w > 0
                && (getBlockState().getValue(BoardBlock.BACKGROUND) != bg
                || getBlockState().getValue(BoardBlock.GLOWING) != (glowing && !text.isBlank())))) {
            level.scheduleTick(worldPosition, panel, 1);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        t.putString("text", text);
        t.putInt("color", color);
        t.putBoolean("bg", bg);
        t.putBoolean("glowing", glowing);
        t.putFloat("size", size);
        t.putInt("span", span);
        t.putInt("w", w);
        t.putInt("h", h);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        text = BoardPackets.clip(t.getString("text"));
        color = t.getInt("color");
        bg = !t.contains("bg") || t.getBoolean("bg");
        glowing = t.getBoolean("glowing");
        size = t.contains("size") ? t.getFloat("size") : 0.8f;
        span = Math.max(1, t.getInt("span"));
        w = t.contains("w") ? Math.clamp(t.getInt("w"), 0, 20) : 1;
        h = t.contains("h") ? Math.clamp(t.getInt("h"), 0, 8) : 1;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider r) {
        return saveWithoutMetadata(r);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
