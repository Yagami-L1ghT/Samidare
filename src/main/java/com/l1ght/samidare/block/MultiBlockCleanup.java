package com.l1ght.samidare.block;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import com.l1ght.samidare.Samidare;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Remember just the unloaded cells of dismantled assemblies, not all assemblies in the world. */
@EventBusSubscriber(modid = Samidare.MOD_ID)
public final class MultiBlockCleanup extends SavedData {
    private static final String FILE = "samidare_assembly_cleanup";
    private static final net.minecraft.world.level.saveddata.SavedDataType<MultiBlockCleanup> FACTORY =
            new net.minecraft.world.level.saveddata.SavedDataType<>(net.minecraft.resources.Identifier.withDefaultNamespace(FILE),
                    level -> new MultiBlockCleanup(), level -> CompoundTag.CODEC.xmap(
                            tag -> load(tag, level.registryAccess()), data -> data.save(new CompoundTag(), level.registryAccess())));
    private record Orphan(BlockState group, BlockPos anchor) {}
    private final LinkedHashMap<Long, Map<BlockPos, Orphan>> pending = new LinkedHashMap<>();

    private static MultiBlockCleanup get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY);
    }

    static void defer(ServerLevel level, BlockPos pos, BlockState group, BlockPos anchor) {
        var data = get(level);
        data.put(pos, new Orphan(group, anchor));
        data.setDirty();
    }

    private void put(BlockPos pos, Orphan orphan) {
        pending.computeIfAbsent(ChunkPos.containing(pos).pack(), key -> new HashMap<>()).put(pos.immutable(), orphan);
    }

    static void reconcile(ServerLevel level, ChunkPos chunk) {
        var data = level.getDataStorage().get(FACTORY);
        if (data == null) return;
        data.reconcile(level, chunk.pack());
    }

    @SubscribeEvent
    public static void retryLoadedChunks(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var data = level.getDataStorage().get(FACTORY);
        if (data == null || data.pending.isEmpty()) return;
        // Load events can precede publication of the FULL chunk. Retain the journal
        // and retry using non-loading lookups instead of assuming the first event was enough.
        var pending = data.pending;
        int budget = Math.min(pending.size(), 16);
        for (int i = 0; i < budget && !pending.isEmpty(); i++) {
            long key = pending.firstEntry().getKey();
            int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
            if (level.getChunkSource().getChunkNow(x, z) != null) data.reconcile(level, key);
            else pending.putLast(key, pending.get(key));
        }
    }

    private void reconcile(ServerLevel level, long chunk) {
        var entries = pending.remove(chunk);
        if (entries == null) return;
        setDirty();
        for (var entry : entries.entrySet()) {
            var pos = entry.getKey();
            var orphan = entry.getValue();
            if (orphan.group().getBlock() instanceof MultiBlock block
                    && block.memberMatches(level.getBlockState(pos), orphan.group(), pos, orphan.anchor())
                    && !block.isComplete(level, orphan.group(), orphan.anchor())) {
                MultiBlock.removeMember(level, pos);
            }
        }
    }

    private static MultiBlockCleanup load(CompoundTag tag, HolderLookup.Provider registries) {
        var result = new MultiBlockCleanup();
        var blocks = registries.lookupOrThrow(Registries.BLOCK);
        for (Tag entry : tag.getListOrEmpty("pending")) {
            if (!(entry instanceof CompoundTag cell)) continue;
            var state = NbtUtils.readBlockState(blocks, cell.getCompoundOrEmpty("state"));
            if (state.getBlock() instanceof MultiBlock) {
                result.put(BlockPos.of(cell.getLongOr("cell", 0L)), new Orphan(state, BlockPos.of(cell.getLongOr("anchor", 0L))));
            }
        }
        return result;
    }

    private CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var cells = new ListTag();
        for (var entries : pending.values()) entries.forEach((pos, orphan) -> {
            var cell = new CompoundTag();
            cell.putLong("cell", pos.asLong());
            cell.putLong("anchor", orphan.anchor().asLong());
            cell.put("state", NbtUtils.writeBlockState(orphan.group()));
            cells.add(cell);
        });
        tag.put("pending", cells);
        return tag;
    }
}
