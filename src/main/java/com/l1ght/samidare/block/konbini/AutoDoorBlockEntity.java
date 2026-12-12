package com.l1ght.samidare.block.konbini;

import net.minecraft.world.phys.AABB;
import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class AutoDoorBlockEntity extends BlockEntity {
    @Override
    public AABB getRenderBoundingBox() {
        var pos = this.getBlockPos();
        return new AABB(pos).inflate(1, 0, 1).expandTowards(0, 1, 0);
    }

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
        float t = net.minecraft.util.Mth.clamp((now - start + partialTick) / TRAVEL_TICKS, 0, 1);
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
        super.onLoad();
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
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("start", start);
        tag.putFloat("from", from);
        tag.putBoolean("opening", opening);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        start = tag.getLong("start");
        from = tag.getFloat("from");
        opening = tag.getBoolean("opening");
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
