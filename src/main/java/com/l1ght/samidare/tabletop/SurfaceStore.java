package com.l1ght.samidare.tabletop;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.FacingBlock;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** One optional attachment per occupied chunk. No table ticker, block entity or hidden carrier. */
public final class SurfaceStore {
    private static final java.util.concurrent.ConcurrentMap<LevelChunk,SurfaceStore> STORES =
            new com.google.common.collect.MapMaker().weakKeys().makeMap();
    private final Map<Long, Tray> records = new ConcurrentHashMap<>();
    private static final String KEY = "samidare:tabletop";
    public static void loadChunk(net.minecraft.world.level.chunk.ChunkAccess chunk,CompoundTag tag) {
        if (!tag.contains(KEY,Tag.TAG_COMPOUND)) return;
        if (chunk instanceof net.minecraft.world.level.chunk.ImposterProtoChunk imp) chunk=imp.getWrapped();
        if (!(chunk instanceof LevelChunk full)) return;
        var store=new SurfaceStore(); store.deserializeNBT(tag.getCompound(KEY));
        if (!store.records.isEmpty()) STORES.put(full,store);
    }
    public static void saveChunk(net.minecraft.world.level.chunk.ChunkAccess chunk,CompoundTag tag) {
        if (chunk instanceof net.minecraft.world.level.chunk.ImposterProtoChunk imp) chunk=imp.getWrapped();
        if (chunk instanceof LevelChunk full) {
            var store=find(full);
            if (store!=null && !store.records.isEmpty()) tag.put(KEY,store.serializeNBT());
        }
    }
    public static final int LIMIT=16;
    public record Placed(int index, SurfacePiece piece, double height, VoxelShape outline, VoxelShape collision) {}
    public record Geometry(BlockState state, List<Placed> parts, VoxelShape solid) {}
    /** Immutable data and a disposable shape snapshot. Identity changes on every successful edit. */
    public static final class Tray {
        public final String owner;
        public final long revision;
        public final List<SurfacePiece> pieces;
        private record Snapshot(double offset,Geometry geometry) {}
        private volatile Snapshot cached;
        private record Collision(Geometry geometry, VoxelShape base, VoxelShape combined) {}
        private volatile Collision collision;
        private VoxelShape collision(BlockState state, VoxelShape base,BlockGetter level,BlockPos pos) {
            var g = geometry(state,level,pos);
            if (g.solid.isEmpty()) return base;
            if (small(state)) return g.solid;
            var last = collision;
            if (last != null && last.geometry == g && last.base == base) return last.combined;
            var combined = Shapes.or(base, g.solid);
            collision = new Collision(g, base, combined);
            return combined;
        }
        private final CompoundTag future;
        Tray(String owner, long revision,List<SurfacePiece> pieces, CompoundTag future) {
            this.owner=owner; this.revision=revision; this.pieces=List.copyOf(pieces); this.future=future;
        }
        public boolean editable() { return future==null && pieces.stream().allMatch(SurfacePiece::known); }
        public Geometry geometry(BlockState state) { return geometry(state,0); }
        public Geometry geometry(BlockState state,BlockGetter level,BlockPos pos) {
            return geometry(state,level==null?0:SurfaceDevices.offset(state,level,pos));
        }
        private Geometry geometry(BlockState state,double offset) {
            var result=cached;
            if (result!=null && result.geometry.state==state && result.offset==offset) return result.geometry;
            var parts=new ArrayList<Placed>();
            var solid=Shapes.empty();
            boolean standalone=state.getBlock() instanceof TableFurniture.Small;
            for (int index=0;index<pieces.size();index++) {
                var p=pieces.get(index);
                if (!p.known()) continue;
                double height=standalone ? 0 : HomeSurfaces.height(state,p);
                if (height<0) continue;
                height+=16*offset;
                var collision=p.soda()?Shapes.empty():p.shape(height,false);
                if (!collision.isEmpty()) solid=Shapes.or(solid,collision);
                parts.add(new Placed(index,p,height,p.shape(height,true),collision));
            }
            var geometry=new Geometry(state,List.copyOf(parts),solid);
            cached=new Snapshot(offset,geometry);
            return geometry;
        }
        CompoundTag save() {
            if (future!=null) return future.copy();
            var t=new CompoundTag(); t.putInt("format",1); t.putString("owner",owner); t.putLong("rev",revision);
            var list=new ListTag(); pieces.forEach(p -> list.add(p.save())); t.put("items",list); return t;
        }
        static Tray load(CompoundTag t) {
            var list=t.getList("items", Tag.TAG_COMPOUND);
            boolean unsupported=t.getInt("format")!=1 || list.size()>LIMIT;
            var pieces=new ArrayList<SurfacePiece>();
            if (!unsupported) for (int i=0;i<list.size();i++) pieces.add(SurfacePiece.load(list.getCompound(i)));
            unsupported |= pieces.stream().anyMatch(piece -> !piece.known());
            return new Tray(t.getString("owner"),t.getLong("rev"),pieces,unsupported?t.copy():null);
        }
    }
    public static Tray standalone(BlockState s) {
        String id=Tabletop.id(s);
        return new Tray(id,0,List.of(SurfacePiece.at(id,16,16,s.getValue(FacingBlock.FACING))),null);
    }
    public static boolean small(BlockState state) { return state.getBlock() instanceof TableFurniture.Small; }
    static LevelChunk chunk(Level level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
    }
    static SurfaceStore find(LevelChunk chunk) { return chunk==null ? null : STORES.get(chunk); }
    static Tray raw(Level level,BlockPos pos) {
        var store=find(chunk(level,pos)); return store==null ? null : store.records.get(pos.asLong());
    }
    public static Tray read(BlockGetter getter,BlockPos pos,BlockState state) {
        Tray tray;
        if (getter instanceof Level level) tray = raw(level,pos);
        else if (getter instanceof LevelChunk chunk) {
            var store = find(chunk);
            tray = store == null ? null : store.records.get(pos.asLong());
        } else return null;
        return tray!=null && tray.owner.equals(Tabletop.id(state)) ? tray : null;
    }
    public static VoxelShape collision(BlockState s,BlockGetter level,BlockPos pos,VoxelShape base) {
        var tray=read(level,pos,s);
        return tray == null ? base : tray.collision(s, base,level,pos);
    }
    static void put(LevelChunk c,BlockPos pos,Tray next) {
        if (next==null) {
            var store=find(c);
            if (store==null) return;
            store.records.remove(pos.asLong());
            if (store.records.isEmpty()) STORES.remove(c,store);
        } else STORES.computeIfAbsent(c,k->new SurfaceStore()).records.put(pos.asLong(),next);
    }
    static boolean replace(ServerLevel level,BlockPos pos,Tray expected,String owner,List<SurfacePiece> items) {
        var c=chunk(level,pos);
        if (c==null || raw(level,pos)!=expected || items.size()>LIMIT) return false;
        // Independent unpredictable revisions also invalidate delayed actions after removal/replacement.
        var next=items.isEmpty()?null:new Tray(owner,ThreadLocalRandom.current().nextLong(1,Long.MAX_VALUE),items,null);
        put(c,pos,next); c.setUnsaved(true);
        SurfacePackets.changed(level,pos,next);
        return true;
    }
    public CompoundTag serializeNBT() {
        var tag=new CompoundTag(); var rows=new ListTag();
        records.forEach((pos,tray)->{ var row=tray.save(); row.putLong("pos",pos); rows.add(row); });
        tag.put("tables",rows); return tag;
    }
    public void deserializeNBT(CompoundTag tag) {
        records.clear(); var rows=tag.getList("tables", Tag.TAG_COMPOUND);
        for(int i=0;i<rows.size();i++) {
            var row=rows.getCompound(i); var tray=Tray.load(row);
            records.put(row.getLong("pos"),tray);
            if (!tray.editable()) com.mojang.logging.LogUtils.getLogger().warn("Keeping unknown tabletop data at {}: {}",BlockPos.of(row.getLong("pos")),tray.owner);
        }
    }
    void each(java.util.function.BiConsumer<BlockPos,Tray> action) { records.forEach((k,v)->action.accept(BlockPos.of(k),v)); }
}
