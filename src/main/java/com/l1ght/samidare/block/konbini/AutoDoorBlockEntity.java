package com.l1ght.samidare.block.konbini;

import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class AutoDoorBlockEntity extends BlockEntity implements com.l1ght.samidare.platform.LoadAware {
    static final int TRAVEL_TICKS = 8;
    private static final int HOLD_TICKS = 18;

    private long start;
    private long holdUntil;
    private float from;
    private boolean opening;

    public AutoDoorBlockEntity(BlockPos pos, BlockState state) {
        super(SamidareContent.AUTO_DOOR_BE.get(), pos, state);
        opening = state.getValue(BlockStateProperties.OPEN);
        from = opening ? 1 : 0;
    }

    public float progress(long now, float partialTick) {
        float t = Math.clamp((now - start + partialTick) / TRAVEL_TICKS, 0, 1);
        return from + ((opening ? 1 : 0) - from) * t * t * (3 - 2 * t);
    }

    void start(long now, boolean moving, boolean open) {
        from = moving ? progress(now, 0) : (getBlockState().getValue(BlockStateProperties.OPEN) ? 1 : 0);
        start = now;
        opening = open;
        setChanged();
    }

    void holdOpen(long now) {
        holdUntil = now + HOLD_TICKS;
    }

    boolean opening() {
        return opening;
    }

    int ticksLeft(long now) {
        return (int) Math.max(0, start + TRAVEL_TICKS - now);
    }

    int holdLeft(long now) {
        return (int) Math.max(0, holdUntil - now);
    }

    @Override
    public void onLoad() {
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            AutoDoorBlock.register(server, worldPosition);
            if (getBlockState().getValue(BlockStateProperties.OPEN)) {
                server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
            }
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof net.minecraft.server.level.ServerLevel server) AutoDoorBlock.unregister(server, worldPosition);
        super.setRemoved();
    }
    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput io261) {
        super.saveAdditional(io261);
        var tag = new CompoundTag();
        try {
        tag.putLong("start", start);
        tag.putFloat("from", from);
        tag.putBoolean("opening", opening);
    } finally { io261.store(com.l1ght.samidare.platform.Storage261.MAP, tag); }
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput io261) {
        super.loadAdditional(io261);
        var tag = io261.read(com.l1ght.samidare.platform.Storage261.MAP).orElseGet(CompoundTag::new);
        start = tag.getLongOr("start", 0L);
        from = tag.getFloatOr("from", 0F);
        opening = tag.getBooleanOr("opening", false);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
