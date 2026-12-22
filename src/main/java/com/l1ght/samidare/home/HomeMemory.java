package com.l1ght.samidare.home;

import com.l1ght.samidare.registry.SamidareContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Only labels, a physical pairing or an active moving part need more than a block state. No server
 * or client ticker, inventory, item capability or save-time chunk lookup.
 */
public final class HomeMemory extends BlockEntity {
    public static final class Appliance extends HomeBlock implements EntityBlock {
        Appliance(Properties p, HomeCatalog.Spec spec) {
            super(p, spec);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
            return new HomeMemory(pos, s);
        }
    }

    public BlockPos target;
    BlockPos source;
    public final String[] labels = {"", "", ""};
    public int travel;
    public boolean returning, alternate;
    public long stamp;

    public HomeMemory(BlockPos pos, BlockState state) {
        super(SamidareContent.HOME_BE.get(), pos, state);
    }

    void sync() {
        setChanged();
        if (level != null)
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    private void write(CompoundTag tag) {
        if (target != null) tag.putLong("target", target.asLong());
        if (source != null) tag.putLong("source", source.asLong());
        if (travel != 0) tag.putInt("distance", travel);
        if (returning) tag.putBoolean("returning", true);
        if (alternate) tag.putBoolean("alternate", true);
        if (stamp != 0) tag.putLong("stamp", stamp);
        for (int i = 0; i < labels.length; i++)
            if (!labels[i].isEmpty()) tag.putString("label" + i, labels[i]);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        target = read(tag, "target");
        source = read(tag, "source");
        travel = Math.clamp(tag.getInt("distance"), 0, 12);
        returning = tag.getBoolean("returning");
        alternate = tag.getBoolean("alternate");
        stamp = tag.getLong("stamp");
        for (int i = 0; i < labels.length; i++) labels[i] = label(tag.getString("label" + i));
    }

    static String label(String input) {
        return input.codePoints()
                .filter(c -> !Character.isISOControl(c) && c != '§')
                .limit(12)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
    }

    private BlockPos read(CompoundTag tag, String key) {
        if (!tag.contains(key)) return null;
        var pos = BlockPos.of(tag.getLong(key));
        return pos.distSqr(worldPosition) <= 32 * 32 ? pos : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var out = new CompoundTag();
        write(out);
        return out;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
