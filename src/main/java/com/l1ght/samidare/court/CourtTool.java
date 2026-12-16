package com.l1ght.samidare.court;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.TriState;
import com.l1ght.samidare.court.CourtPackets.Click;
import com.l1ght.samidare.registry.SamidareContent;
import static com.l1ght.samidare.court.CourtGeometry.*;
import static com.l1ght.samidare.court.CourtStore.*;

/** Server-authoritative tool. Clients send clicks, never geometry, ownership or a block list. */
public final class CourtTool {
    private CourtTool() {}
    public static boolean held(ItemStack stack) {
        var block=SamidareContent.BLOCKS_BY_ID.get(ITEM);
        return !stack.isEmpty() && block!=null && stack.is(block.get().asItem());
    }
    private static class Session {
        ResourceKey<Level> dimension;
        long draft,lastPin;
        int plane,slot;
        Mode mode;
        final List<Point> pins=new ArrayList<>();
        final Deque<Stroke> history=new ArrayDeque<>();
        long tick=-1;
        int clicks;
    }
    private static final Map<ServerPlayer,Session> SESSIONS=new WeakHashMap<>();
    private static long nextId() { return ThreadLocalRandom.current().nextLong(1,Long.MAX_VALUE); }
    public static Stroke pick(Level l,BlockPos pos,int h,Point aim) {
        double best=Double.POSITIVE_INFINITY; Stroke hit=null;
        for(var line:at(l,pos,h)) {
            double distance=line.path().distance(aim);
            if(distance<=line.width()/64d+.09 && distance<=best+1e-7) { best=distance; hit=line; }
        }
        return hit;
    }
    public enum Purpose { COMMIT, HUD, PREVIEW }
    public record Drawing(Stroke stroke,Set<Cell> cells,Map<Cell,List<List<Point>>> tiles) {}
    public record Plan(List<Drawing> strokes,String error,int count) {
        public boolean valid() { return error==null; }
        static Plan invalid(String reason) { return new Plan(List.of(),reason,0); }
    }
    private static boolean available(LevelChunk chunk,BlockPos pos,int h) {
        if(chunk==null || height(chunk.getBlockState(pos))!=h) return false;
        if(h==1) return true;
        var over=chunk.getBlockState(pos.above());
        return over.isAir() || over.is(SamidareContent.BLOCKS_BY_ID.get("school_track_finish_mark").get());
    }
    /** Same constraints in the HUD and on commit. No call to getChunk(x,z) or load-on-demand access. */
    public static Plan plan(Level level,Click c,int plane,List<Point> pins,Stroke selected,Purpose purpose) {
        boolean copy=c.mode()==Mode.PARALLEL, erase=c.mode()==Mode.ERASE;
        if((copy || erase) && selected==null) return Plan.invalid("select");
        var drawings=new ArrayList<Drawing>();
        var touched=new HashMap<Cell,Integer>();
        var additions=new IdentityHashMap<LevelChunk,Integer>();
        boolean guide=c.mode()==Mode.ARC && pins.size()==2;
        String error=null;
        LevelChunk ch=null;
        for(int i=1;i<=(copy ? c.copies() : 1);i++) {
            Path path=copy ? selected.path().offset(i*c.gap()/32d) : erase ? selected.path() : fit(c.mode(),pins);
            int width=copy || erase ? selected.width() : c.width();
            if(path==null || !path.valid(width)) return Plan.invalid("size");
            var stroke=erase ? selected : new Stroke(purpose==Purpose.COMMIT ? nextId() : i,plane,width,path);
            Map<Cell,List<List<Point>>> tiles=purpose==Purpose.PREVIEW ? path.tiles(width) : Map.of();
            var cells=purpose==Purpose.PREVIEW ? tiles.keySet() : path.cells(width);
            if(cells.isEmpty()) return Plan.invalid("size");
            var seen=Collections.newSetFromMap(new IdentityHashMap<LevelChunk,Boolean>());
            var it=cells.iterator();
            while(it.hasNext()) {
                Cell cell=it.next(); var p=stroke.pos(cell);
                if(ch==null || ch.getPos().x!=(cell.x()>>4) || ch.getPos().z!=(cell.z()>>4)) ch=chunk(level,p);
                if(ch==null) { error="unloaded"; continue; }
                var store=find(ch);
                if(erase) {
                    if(store==null || !store.tile(plane,index(p)).contains(stroke)) { it.remove(); continue; }
                } else if(!guide && !available(ch,p,stroke.height())) error="floor";
                if(!level.getWorldBorder().isWithinBounds(p)) error="denied";
                int count=touched.merge(cell,1,Integer::sum);
                if(touched.size()>4096) return Plan.invalid("size");
                // A two-pin arc is only a chord guide: it need not be paintable.
                if(store==null || guide || erase) continue;
                if(seen.add(ch) && !store.writable(additions.merge(ch,1,Integer::sum))) error="limit";
                var lines=store.tile(plane,index(p));
                if(lines.size()+count>MAX_PER_TILE) error="limit";
                for(var line:lines) if(line.width()==width && line.path().sameTrace(path)) { error="duplicate"; break; }
            }
            drawings.add(new Drawing(stroke,cells,tiles));
        }
        return new Plan(drawings,error,touched.size());
    }
    private static boolean permitted(ServerPlayer p,BlockPos pos,Vec3 location) {
        var l=p.serverLevel();
        if(!l.getWorldBorder().isWithinBounds(pos) || !l.mayInteract(p,pos) || !p.mayUseItemAt(pos,Direction.UP,p.getMainHandItem())) return false;
        var hit=new BlockHitResult(location,Direction.UP,pos,false);
        var event=CommonHooks.onRightClickBlock(p,InteractionHand.MAIN_HAND,pos,hit);
        return !event.isCanceled() && event.getUseItem()!=TriState.FALSE && event.getUseBlock()!=TriState.FALSE;
    }
    private static boolean valid(Click c) {
        return c.step()>=0 && c.step()<c.mode().clicks && c.x()>=0 && c.x()<=32 && c.z()>=0 && c.z()<=32
                && c.width()>=1 && c.width()<=8 && (c.snap()==1 || c.snap()==8 || c.snap()==16 || c.snap()==32)
                && Math.abs(c.gap())>=8 && Math.abs(c.gap())<=128 && c.copies()>=1 && c.copies()<=8;
    }
    static String click(ServerPlayer player,Click c) {
        var level=player.serverLevel(); var stack=player.getMainHandItem();
        if(!held(stack) || !player.mayBuild() || player.isSpectator() || player.getCooldowns().isOnCooldown(stack.getItem())) return "denied";
        var s=SESSIONS.computeIfAbsent(player,k->new Session());
        if(s.dimension!=level.dimension()) { s.pins.clear(); s.history.clear(); s.dimension=level.dimension(); }
        long now=level.getGameTime();
        if(s.tick!=now) { s.clicks=0; s.tick=now; }
        if(++s.clicks>4) return "denied";
        if(c.step()==-1 && c.mode()==Mode.ERASE) {
            s.pins.clear();
            var last=s.history.peekLast();
            if(last==null) return "empty";
            var result=erase(player,last);
            if(result==null || result.equals("gone")) s.history.removeLast();
            return result==null ? "undone" : result;
        }
        if(!valid(c) || level.isOutsideBuildHeight(c.floor()) || !player.canInteractWithBlock(c.floor(),.25)) return "denied";
        var ch=chunk(level,c.floor()); if(ch==null) return "unloaded";
        int h=height(ch.getBlockState(c.floor())); if(h==0) return "floor";
        int plane=2*c.floor().getY()+h;
        Point aim=c.point(); Vec3 hit=new Vec3(aim.x(),plane*.5,aim.z());
        if(player.getEyePosition().distanceTo(hit)>player.blockInteractionRange()+.35 || !permitted(player,c.floor(),hit)) return "denied";
        if(c.mode()==Mode.ERASE || c.mode()==Mode.PARALLEL) {
            s.pins.clear();
            var selected=pick(level,c.floor(),h,aim);
            if(selected==null || selected.id()!=c.target()) return "select";
            if(c.mode()==Mode.ERASE) {
                String error=erase(player,selected);
                if(error==null) s.history.remove(selected);
                return error==null ? "erased" : error;
            }
            return paint(player,s,plan(level,c,plane,List.of(),selected,Purpose.COMMIT));
        }
        if(c.step()==0) {
            s.pins.clear(); s.draft=c.draft(); s.plane=plane; s.mode=c.mode(); s.slot=player.getInventory().selected;
        } else if(s.draft!=c.draft() || s.pins.size()<c.step() || now-s.lastPin>20*300 || s.mode!=c.mode() || s.slot!=player.getInventory().selected) return "expired";
        if(plane!=s.plane) return "floor";
        while(s.pins.size()>c.step()) s.pins.removeLast();
        s.pins.add(aim.snap(c.snap())); s.lastPin=now;
        if(s.pins.size()<c.mode().clicks) return null;
        var plan=plan(level,c,plane,s.pins,null,Purpose.COMMIT); s.pins.clear();
        return paint(player,s,plan);
    }
    private static String paint(ServerPlayer player,Session session,Plan plan) {
        if(!plan.valid()) return plan.error();
        var l=player.serverLevel(); int count=plan.strokes.size();
        if(!player.isCreative() && player.getMainHandItem().getCount()<count) return "cost";
        var edits=new LinkedHashMap<LevelChunk,List<Part>>();
        for(var drawing:plan.strokes) {
            var stroke=drawing.stroke;
            var masks=new LinkedHashMap<LevelChunk,BitSet>();
            for(Cell cell:drawing.cells) {
                var pos=stroke.pos(cell); var c=chunk(l,pos);
                if(c==null) return "unloaded";
                if(!permitted(player,pos,new Vec3(pos.getX()+.5,stroke.plane()*.5,pos.getZ()+.5))) return "denied";
                masks.computeIfAbsent(c,k->new BitSet()).set(index(pos));
            }
            masks.forEach((c,mask)->edits.computeIfAbsent(c,k->new ArrayList<>()).add(new Part(stroke,mask)));
        }
        // Protection callbacks can change a block. Recheck the whole support before the first write.
        for(var entry:edits.entrySet()) {
            var ch=entry.getKey();
            if(l.getChunkSource().getChunkNow(ch.getPos().x,ch.getPos().z)!=ch) return "unloaded";
            var store=find(ch);
            if(store!=null && !store.writable(entry.getValue().size())) return "limit";
            for(var part:entry.getValue()) {
                var stroke=part.stroke(); var bits=part.cells();
                if(store!=null && store.part(stroke.id())!=null) return "limit";
                for(int i=bits.nextSetBit(0);i>=0;i=bits.nextSetBit(i+1)) {
                    var p=ch.getPos().getBlockAt(i&15,stroke.y(),i>>4);
                    if(!available(ch,p,stroke.height())) return "floor";
                    if(store!=null) for(var line:store.tile(stroke.plane(),i)) {
                        if(line.width()==stroke.width() && line.path().sameTrace(stroke.path())) return "duplicate";
                    }
                }
            }
        }
        if(!held(player.getMainHandItem()) || !player.isCreative() && player.getMainHandItem().getCount()<count) return "cost";
        if(!commit(l,edits)) return "limit";
        if(!player.isCreative()) player.getMainHandItem().shrink(count);
        for(var drawing:plan.strokes) {
            session.history.addLast(drawing.stroke);
            if(session.history.size()>32) session.history.removeFirst();
        }
        return "painted";
    }
    private static String erase(ServerPlayer player,Stroke stroke) {
        var l=player.serverLevel(); var edits=new LinkedHashMap<LevelChunk,List<Part>>();
        for(Cell cell:stroke.path().cells(stroke.width())) {
            var p=stroke.pos(cell); var c=chunk(l,p); if(c==null) return "unloaded";
            var store=find(c); var part=store==null ? null : store.part(stroke.id());
            if(part==null || !part.cells().get(index(p))) continue;
            if(!part.stroke().equals(stroke) || !permitted(player,p,new Vec3(cell.x()+.5,stroke.plane()*.5,cell.z()+.5))) return "denied";
            edits.putIfAbsent(c,List.of(new Part(stroke,new BitSet())));
        }
        if(edits.isEmpty()) return "gone";
        return commit(l,edits) ? null : "denied";
    }
}
