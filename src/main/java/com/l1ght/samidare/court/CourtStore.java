package com.l1ght.samidare.court;

import com.l1ght.samidare.platform.Entries;
import com.l1ght.samidare.Samidare;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import static com.l1ght.samidare.court.CourtGeometry.*;

/** Sparse, independently loadable fragments. No root chunk, ticking block or persisted mesh. */
public final class CourtStore {
    private static final java.util.concurrent.ConcurrentMap<LevelChunk,CourtStore> STORES =
            new com.google.common.collect.MapMaker().weakKeys().makeMap();
    private static final String KEY="samidare:court_lines";
    public static void loadChunk(net.minecraft.world.level.chunk.ChunkAccess chunk, CompoundTag root) {
        if (!com.l1ght.samidare.platform.Storage261.has(root, KEY, Tag.TAG_COMPOUND)) return;
        if (chunk instanceof net.minecraft.world.level.chunk.ImposterProtoChunk imp) chunk=imp.getWrapped();
        if (!(chunk instanceof LevelChunk full)) return;
        var saved=new CourtStore(); saved.deserializeNBT(root.getCompoundOrEmpty(KEY));
        if (saved.unknown!=null || !saved.data.parts.isEmpty()) STORES.put(full,saved);
    }
    public static void saveChunk(net.minecraft.world.level.chunk.ChunkAccess chunk, CompoundTag root) {
        if (chunk instanceof net.minecraft.world.level.chunk.ImposterProtoChunk imp) chunk=imp.getWrapped();
        if (!(chunk instanceof LevelChunk full)) return;
        var saved=STORES.get(full);
        if (saved!=null) root.put(KEY,saved.serializeNBT());
    }
    public static final int MAX_STROKES=256, MAX_PER_TILE=12;
    public static final String ITEM="school_track_lane_mark";
    public static final Set<String> FLOORS=Set.of("gym_maple_floor","floor_slab_gym_wood","sports_track_red","sports_track_blue","sports_soft_surface");
    public static int height(String name) { return name.equals("floor_slab_gym_wood") ? 1 : FLOORS.contains(name) ? 2 : 0; }
    public static int height(BlockState state) {
        var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals(Samidare.MOD_ID) ? height(id.getPath()) : 0;
    }
    /** Plane in half-block units. Includes the surface height, including at negative world Y. */
    public record Stroke(long id,int plane,int width,Path path) {
        public int y() { return (plane-1)>>1; }
        public int height() { return plane-2*y(); }
        public BlockPos pos(Cell c) { return new BlockPos(c.x(),y(),c.z()); }
    }
    static int index(int x,int z) { return (z&15)*16+(x&15); }
    static int index(BlockPos p) { return index(p.getX(),p.getZ()); }
    static int key(int plane,int cell) { return (plane<<8)|cell; }
    record Part(Stroke stroke, BitSet cells) {
        CompoundTag save() {
            var tag=new CompoundTag(); var path=stroke.path;
            tag.putLong("id",stroke.id); tag.putInt("plane",stroke.plane); tag.putByte("w",(byte)stroke.width);
            tag.putDouble("x",path.origin().x()); tag.putDouble("z",path.origin().z());
            tag.putDouble("u",path.vector().x()); tag.putDouble("v",path.vector().z()); tag.putDouble("a",path.sweep());
            tag.putLongArray("cells",cells.toLongArray());
            return tag;
        }
        static Part load(CompoundTag t) {
            // The NBT getters silently coerce missing fields to zero. Never interpret
            // a malformed coordinate as a valid line through the origin.
            if(!com.l1ght.samidare.platform.Storage261.has(t, "id", Tag.TAG_LONG) || !com.l1ght.samidare.platform.Storage261.has(t, "plane", Tag.TAG_INT) || !com.l1ght.samidare.platform.Storage261.has(t, "w", Tag.TAG_BYTE)
                    || !com.l1ght.samidare.platform.Storage261.has(t, "x", Tag.TAG_DOUBLE) || !com.l1ght.samidare.platform.Storage261.has(t, "z", Tag.TAG_DOUBLE)
                    || !com.l1ght.samidare.platform.Storage261.has(t, "u", Tag.TAG_DOUBLE) || !com.l1ght.samidare.platform.Storage261.has(t, "v", Tag.TAG_DOUBLE)
                    || !com.l1ght.samidare.platform.Storage261.has(t, "a", Tag.TAG_DOUBLE) || !com.l1ght.samidare.platform.Storage261.has(t, "cells", Tag.TAG_LONG_ARRAY)) return null;
            var path=new Path(new Point(t.getDoubleOr("x", 0D),t.getDoubleOr("z", 0D)),new Point(t.getDoubleOr("u", 0D),t.getDoubleOr("v", 0D)),t.getDoubleOr("a", 0D));
            var stroke=new Stroke(t.getLongOr("id", 0L),t.getIntOr("plane", 0),t.getByteOr("w", (byte)0),path);
            var mask=t.getLongArray("cells").orElseGet(() -> new long[0]);
            if(stroke.id==0 || stroke.plane < -8192 || stroke.plane>8192 || !path.valid(stroke.width) || mask.length>4) return null;
            return new Part(stroke,BitSet.valueOf(mask));
        }
    }
    // Published snapshots are never mutated by the main thread while chunk workers or saves read them.
    private record Snapshot(Map<Long,Part> parts,Map<Integer,List<Stroke>> tiles) {}
    private static final Snapshot EMPTY=new Snapshot(Map.of(),Map.of());
    private volatile Snapshot data=EMPTY;
    private CompoundTag unknown;
    private static Snapshot snapshot(Map<Long,Part> parts) {
        if(parts.isEmpty()) return EMPTY;
        var tiles=new HashMap<Integer,List<Stroke>>();
        for(var p:parts.values()) {
            for(int i=p.cells.nextSetBit(0);i>=0;i=p.cells.nextSetBit(i+1)) {
                var list=tiles.computeIfAbsent(key(p.stroke.plane,i),k->new ArrayList<>());
                if(list.size()>=MAX_PER_TILE) return null;
                list.add(p.stroke);
            }
        }
        tiles.replaceAll((k,v)->List.copyOf(v));
        return new Snapshot(parts,tiles);
    }
    static LevelChunk chunk(Level l,BlockPos p) { return l==null ? null : l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4); }
    static CourtStore find(LevelChunk c) { return c==null ? null : STORES.get(c); }
    public static List<Stroke> at(Level l,BlockPos p,int height) {
        var store=find(chunk(l,p));
        return store==null ? List.of() : store.tile(2*p.getY()+height,index(p));
    }
    List<Stroke> tile(int plane,int idx) { return data.tiles.getOrDefault(key(plane,idx),List.of()); }
    Part part(long id) { return data.parts.get(id); }
    boolean writable(int extra) { return unknown==null && data.parts.size()+extra<=MAX_STROKES; }
    /** Prepare every replacement first. No level writes, neighbor updates or chunk loads during validation. */
    static boolean commit(ServerLevel level,Map<LevelChunk,List<Part>> edits) {
        var updates=new LinkedHashMap<LevelChunk,Snapshot>();
        for(var e:edits.entrySet()) {
            var c=e.getKey(); var store=find(c);
            if(level.getChunkSource().getChunkNow(c.getPos().x(),c.getPos().z())!=c || store!=null && store.unknown!=null) return false;
            var next=replace(store,e.getValue());
            if(next==null) return false;
            updates.put(c,next);
        }
        for(var e:updates.entrySet()) {
            install(e.getKey(),e.getValue()); e.getKey().markUnsaved();
        }
        edits.forEach((c,parts)->CourtPackets.changed(level,c,parts));
        return !updates.isEmpty();
    }
    private static Snapshot replace(CourtStore old,List<Part> changes) {
        var parts=new LinkedHashMap<Long,Part>();
        if(old!=null) parts.putAll(old.data.parts);
        for(var p:changes) {
            if(p.cells.isEmpty()) parts.remove(p.stroke.id);
            else parts.put(p.stroke.id,p);
        }
        return parts.size()>MAX_STROKES ? null : snapshot(parts);
    }
    private static void install(LevelChunk c,Snapshot next) {
        if(next==EMPTY) STORES.remove(c); else STORES.computeIfAbsent(c,k->new CourtStore()).data=next;
    }
    static ListTag rows(Collection<Part> parts) {
        var rows=new ListTag(); for(var p:parts) rows.add(p.save()); return rows;
    }
    ListTag all() { return rows(data.parts.values()); }
    static void sync(Level level,LevelChunk c,boolean full,ListTag rows) {
        if(rows.size()>MAX_STROKES || !rows.isEmpty() && rows.stream().anyMatch(row->!(row instanceof CompoundTag))) return;
        var changes=new ArrayList<Part>();
        for(int i=0;i<rows.size();i++) { var p=Part.load(rows.getCompoundOrEmpty(i)); if(p==null) return; changes.add(p); }
        var old=find(c); var next=replace(full?null:old,changes);
        if(next==null) return;
        var dirty=new HashSet<Integer>();
        if(full && old!=null) old.data.parts.values().forEach(p->dirty.add(p.stroke.y()>>4));
        changes.forEach(p->dirty.add(p.stroke.y()>>4));
        install(c,next);
        for(int section:dirty) {
            var pos=c.getPos().getBlockAt(8,section*16+8,8);
            var s=c.getBlockState(pos); level.sendBlockUpdated(pos,s,s,2);
        }
    }
    // The hot block-change hook only performs an identity check for unrelated blocks.
    private static final class Eligible {
        static final Set<net.minecraft.world.level.block.Block> BLOCKS=FLOORS.stream()
                .map(id -> (net.minecraft.world.level.block.Block)com.l1ght.samidare.registry.SamidareContent.BLOCKS_BY_ID.get(id).get())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }
    /** Removing a floor only clears its own paint. A replacement never resurrects it. */
    public static void changed(ServerLevel l,BlockPos pos,BlockState before,BlockState after) {
        if(before.getBlock()==after.getBlock() || before.isAir() || !Eligible.BLOCKS.contains(before.getBlock())) return;
        int height=height(before); if(height==0) return;
        var c=chunk(l,pos); var store=find(c);
        if(store==null || store.unknown!=null) return;
        int cell=index(pos), tile=key(2*pos.getY()+height,cell);
        var current=store.data;
        var strokes=current.tiles.get(tile);
        if(strokes==null) return;
        // Only the deleted cell changes membership. Reuse all other immutable
        // tile lists instead of rebuilding every intersection on each /fill edit.
        var parts=new LinkedHashMap<>(current.parts);
        var changes=new ArrayList<Part>(strokes.size());
        for(var stroke:strokes) {
            var cells=(BitSet)current.parts.get(stroke.id).cells.clone(); cells.clear(cell);
            var part=new Part(stroke,cells);
            if(cells.isEmpty()) parts.remove(stroke.id); else parts.put(stroke.id,part);
            changes.add(part);
        }
        var tiles=new HashMap<>(current.tiles);
        tiles.remove(tile);
        install(c,parts.isEmpty() ? EMPTY : new Snapshot(parts,tiles));
        c.markUnsaved();
        CourtPackets.changed(l,c,changes);
    }
    public CompoundTag serializeNBT( ) {
        if(unknown!=null) return unknown.copy();
        var t=new CompoundTag(); t.putInt("version",1); t.put("lines",all()); return t;
    }
    public void deserializeNBT(CompoundTag t) {
        data=EMPTY; unknown=t.copy();
        if(!com.l1ght.samidare.platform.Storage261.has(t, "version", Tag.TAG_INT) || t.getIntOr("version", 0)!=1 || !(t.get("lines") instanceof ListTag rows)
                || rows.size()>MAX_STROKES || !rows.isEmpty() && rows.stream().anyMatch(row->!(row instanceof CompoundTag))) return;
        var stored=new LinkedHashMap<Long,Part>();
        for(int i=0;i<rows.size();i++) {
            var p=Part.load(rows.getCompoundOrEmpty(i));
            if(p==null || p.cells.isEmpty() || stored.put(p.stroke.id,p)!=null) return;
        }
        var loaded=snapshot(stored);
        if(loaded!=null) { data=loaded; unknown=null; }
    }
}
