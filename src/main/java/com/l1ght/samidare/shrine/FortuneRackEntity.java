package com.l1ght.samidare.shrine;

import com.l1ght.samidare.registry.ShrineContent;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Old count-only ties remain decorative; newly attached slips retain their actual item and author. */
public final class FortuneRackEntity extends BlockEntity {
    record Slip(UUID owner, ItemStack item) {}
    private final List<Slip> slips = new ArrayList<>(4);

    public FortuneRackEntity(BlockPos pos, BlockState state) {
        super(ShrineContent.FORTUNE_RACK_BE.get(), pos, state);
    }

    int size() { return slips.size(); }
    Slip slip(int index) { return slips.get(index); }
    List<Slip> slips() { return List.copyOf(slips); }

    void tie(UUID owner, ItemStack item) {
        if (slips.size() >= 4) return;
        slips.add(new Slip(owner, item.copyWithCount(1)));
        setChanged();
    }

    ItemStack untie(int index) {
        var removed = slips.remove(index).item();
        setChanged();
        return removed;
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput io261) {
        super.saveAdditional(io261);
        var registries = getLevel().registryAccess();
        var tag = new CompoundTag();
        try {
        var list = new ListTag();
        for (var slip : slips) {
            var entry = new CompoundTag();
            entry.store("owner", net.minecraft.core.UUIDUtil.CODEC, slip.owner());
            entry.store("item", ItemStack.CODEC, registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), slip.item());
            list.add(entry);
        }
        tag.put("slips", list);
    } finally { io261.store(com.l1ght.samidare.platform.Storage261.MAP, tag); }
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput io261) {
        super.loadAdditional(io261);
        var registries = io261.lookup();
        var tag = io261.read(com.l1ght.samidare.platform.Storage261.MAP).orElseGet(CompoundTag::new);
        slips.clear();
        for (Tag value : tag.getListOrEmpty("slips")) {
            if (slips.size() == 4) break;
            if (!(value instanceof CompoundTag entry)) continue;
            var item = entry.read("item", ItemStack.CODEC, registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE)).orElse(ItemStack.EMPTY);
            var owner = entry.read("owner", net.minecraft.core.UUIDUtil.CODEC);
            if (owner.isPresent() && item.getItem() instanceof ShrineItems.Omikuji) {
                slips.add(new Slip(owner.get(), item.copyWithCount(1)));
            }
        }
    }
}
