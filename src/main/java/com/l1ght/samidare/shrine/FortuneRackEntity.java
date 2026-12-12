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
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        var list = new ListTag();
        for (var slip : slips) {
            var entry = new CompoundTag();
            entry.putUUID("owner", slip.owner());
            entry.put("item", slip.item().save(registries));
            list.add(entry);
        }
        tag.put("slips", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        slips.clear();
        for (Tag value : tag.getList("slips", Tag.TAG_COMPOUND)) {
            if (slips.size() == 4) break;
            var entry = (CompoundTag) value;
            var item = ItemStack.parseOptional(registries, entry.getCompound("item"));
            if (entry.hasUUID("owner") && item.getItem() instanceof ShrineItems.Omikuji) {
                slips.add(new Slip(entry.getUUID("owner"), item.copyWithCount(1)));
            }
        }
    }
}
