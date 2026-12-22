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
    public BoardDrawing drawing = BoardDrawing.EMPTY;
    public BoardStyle style = BoardStyle.DEFAULT;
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
        if (level != null && !level.isClientSide() && getBlockState().getBlock() instanceof StationSignBlock station) {
            level.scheduleTick(worldPosition, station, 1);
        }
        if (level != null && !level.isClientSide() && getBlockState().getBlock() instanceof BoardBlock panel
                && (w * h > 1 || panel.kind == Board.Kind.SIGN && w > 0
                && (getBlockState().getValue(BoardBlock.BACKGROUND) != bg
                || getBlockState().getValue(BoardBlock.GLOWING) != (glowing && !text.isBlank())))) {
            level.scheduleTick(worldPosition, panel, 1);
        }
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput io261) {
        super.saveAdditional(io261);
        var t = new CompoundTag();
        try {
        t.putString("text", text);
        t.putInt("color", color);
        t.putBoolean("bg", bg);
        t.putBoolean("glowing", glowing);
        t.putFloat("size", size);
        style.save(t);
        drawing.save(t);
        t.putInt("span", span);
        t.putInt("w", w);
        t.putInt("h", h);
    } finally { io261.store(com.l1ght.samidare.platform.Storage261.MAP, t); }
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput io261) {
        super.loadAdditional(io261);
        var t = io261.read(com.l1ght.samidare.platform.Storage261.MAP).orElseGet(CompoundTag::new);
        text = BoardPackets.clip(t.getStringOr("text", ""));
        color = t.contains("color") ? t.getIntOr("color", 0) : Board.PALETTE[0];
        bg = !t.contains("bg") || t.getBooleanOr("bg", false);
        glowing = t.getBooleanOr("glowing", false);
        size = BoardStyle.size(t, .8f);
        style = BoardStyle.load(t);
        drawing = BoardDrawing.load(t, getBlockState());
        if (getBlockState().getBlock() instanceof StationSignBlock) {
            size = Math.max(.3f, size);
            style = BoardStyle.DEFAULT;
        } else if (getBlockState().getBlock() instanceof BoardBlock panel && panel.kind == Board.Kind.SIGN) {
            text = BoardStyle.clean(text, BoardStyle.LETTER_LIMIT, true);
            if (style.flatOnly()) style = BoardStyle.DEFAULT;
        }
        span = Math.max(1, t.getIntOr("span", 0));
        w = t.contains("w") ? Math.clamp(t.getIntOr("w", 0), 0, 20) : 1;
        h = t.contains("h") ? Math.clamp(t.getIntOr("h", 0), 0, 8) : 1;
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
