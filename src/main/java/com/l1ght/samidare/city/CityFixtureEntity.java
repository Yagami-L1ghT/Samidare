package com.l1ght.samidare.city;

import com.l1ght.samidare.block.FurnitureSeat;
import com.l1ght.samidare.registry.SamidareContent;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class CityFixtureEntity extends BlockEntity {
    private List<String> text = List.of();
    private final UUID instance = UUID.randomUUID();
    private int revision;
    private int seats;
    // Client only. Keep IDs, not entity references, and allocate only for occupied rides.
    private int[] trackedMounts;
    private long leftHit;
    private long rightHit;
    private long transitionStart;
    private String previousPose = "";

    public CityFixtureEntity(BlockPos pos, BlockState state) {
        super(SamidareContent.CITY_FIXTURE_BE.get(), pos, state);
    }

    public boolean hasCustomText() {
        return !text.isEmpty();
    }

    public List<String> text() {
        return text;
    }

    public int revision() {
        return revision;
    }

    UUID instance() {
        return instance;
    }

    void edit(List<String> values) {
        if (text.equals(values)) return;
        text = List.copyOf(values);
        revision++;
        changed(true);
    }

    public int seats() {
        int mask = seats;
        if (trackedMounts == null || level == null) return mask;
        // Passengers and the fixture arrive independently. A tracked rider is positive
        // evidence even if the anchor still reports an empty seat. Beyond entity tracking
        // range the server's block-entity mask remains the only source of occupancy.
        for (int slot = 0; slot < trackedMounts.length; slot++) {
            int id = trackedMounts[slot];
            if (id != 0 && (mask & (1 << slot)) == 0 && level.getEntity(id) instanceof FurnitureSeat mount
                    && !mount.isRemoved() && mount.isVehicle()) mask |= 1 << slot;
        }
        return mask;
    }

    public void trackClientMount(int slot, FurnitureSeat mount) {
        if (slot < 0 || slot > 1 || level == null || !level.isClientSide()) return;
        if (mount.isVehicle()) {
            if (trackedMounts == null) trackedMounts = new int[2];
            trackedMounts[slot] = mount.getId();
        } else if (trackedMounts != null && trackedMounts[slot] == mount.getId()) {
            // A late dismount from the previous occupant must not clear a replacement.
            trackedMounts[slot] = 0;
            // Untracking the mount is not evidence that a distant rider got off.
            if (!mount.isRemoved()) seats &= ~(1 << slot);
            if (trackedMounts[0] == 0 && trackedMounts[1] == 0) trackedMounts = null;
        }
    }

    public String previousPose() {
        return previousPose;
    }

    public long transitionStart() {
        return transitionStart;
    }

    void transition(String previous) {
        previousPose = previous;
        transitionStart = level.getGameTime();
        changed(false);
    }

    public void seat(int slot, boolean occupied) {
        int updated = occupied ? seats | (1 << slot) : seats & ~(1 << slot);
        if (updated == seats) return;
        seats = updated;
        changed(false);
    }

    public void hit(int side, long until) {
        if (side == 0) leftHit = until;
        else rightHit = until;
        setChanged();
    }

    public void clearHits() {
        leftHit = rightHit = 0;
        setChanged();
    }

    long leftHit() {
        return leftHit;
    }

    long rightHit() {
        return rightHit;
    }

    private void changed(boolean rebuildAll) {
        setChanged();
        if (level == null || level.isClientSide()) return;
        BlockState state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        if (rebuildAll && state.getBlock() instanceof CityFixtureBlock block) {
            for (BlockPos pos : block.cells(state, worldPosition)) {
                if (!worldPosition.equals(pos) && level.hasChunkAt(pos)) {
                    BlockState member = level.getBlockState(pos);
                    level.sendBlockUpdated(pos, member, member, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput storage261) {
        super.saveAdditional(storage261);
        CompoundTag tag = new CompoundTag();
        var fields = new ListTag();
        text.forEach(value -> fields.add(StringTag.valueOf(value)));
        if (!fields.isEmpty()) tag.put("fields", fields);
        tag.putInt("revision", revision);
        tag.putLong("left_hit", leftHit);
        tag.putLong("right_hit", rightHit);
        tag.putString("previous_pose", previousPose);
        tag.putLong("transition_start", transitionStart);
        storage261.store(tag);
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput storage261) {
        super.loadAdditional(storage261);
        CompoundTag tag = storage261.read(com.mojang.serialization.MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
        var fields = tag.getListOrEmpty("fields");
        var values = new ArrayList<String>(fields.size());
        for (int i = 0; i < fields.size(); i++) values.add(fields.getString(i).orElse(""));
        text = List.copyOf(values);
        revision = tag.getIntOr("revision", 0);
        leftHit = tag.getLongOr("left_hit", 0L);
        rightHit = tag.getLongOr("right_hit", 0L);
        previousPose = tag.getStringOr("previous_pose", "");
        transitionStart = tag.getLongOr("transition_start", 0L);
        if (tag.contains("seats")) seats = tag.getIntOr("seats", 0);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        CompoundTag tag = saveWithoutMetadata(lookup);
        tag.putInt("seats", seats);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection connection, net.minecraft.world.level.storage.ValueInput input) {
        super.onDataPacket(connection, input);
        if (level == null || !(getBlockState().getBlock() instanceof CityFixtureBlock block) || !block.spec().editable()) return;
        for (BlockPos pos : block.cells(getBlockState(), worldPosition)) {
            BlockState state = level.getBlockState(pos);
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }
}
