package com.l1ght.samidare.tabletop;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** DDA visits the cell under the ray too: a cup can be entirely above a full-height countertop. */
public final class SurfaceTarget extends BlockHitResult {
    public final SurfaceStore.Placed part;
    public final long revision;
    private SurfaceTarget(BlockHitResult hit, BlockPos pos, SurfaceStore.Placed part, long revision) {
        super(hit.getLocation(),hit.getDirection(),pos.immutable(),hit.isInside());
        this.part=part; this.revision=revision;
    }
    public static HitResult pick(Player player, float partial, double reach, HitResult original) {
        if (player.isSpectator()) return original;
        var start=player.getEyePosition(partial);
        var end=start.add(player.getViewVector(partial).scale(reach));
        return trace(player.level(),start,end,original);
    }
    /** Re-clip the requested contact, not the last movement packet's possibly stale camera angles. */
    static boolean visibleTop(Player player,BlockHitResult requested){return visibleTop(player,requested,false);}
    static boolean visibleTop(Player player, BlockHitResult requested,boolean mount) {
        Vec3 start = player.getEyePosition(), point = requested.getLocation();
        if (!(start.distanceToSqr(point) <= Math.pow((player.isCreative() ? 5.0 : 4.5) + .125, 2))) return false;
        var end = point.add(point.subtract(start).normalize().scale(.01));
        var level = player.level();
        var vanilla = level.clip(new net.minecraft.world.level.ClipContext(start,end,
                net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,player));
        var hit = trace(level,start,end,vanilla);
        return hit instanceof BlockHitResult target && !(hit instanceof SurfaceTarget) && hit.getType()==Type.BLOCK
                && target.getBlockPos().equals(requested.getBlockPos()) && (mount || target.getDirection()==net.minecraft.core.Direction.UP)
                && target.getLocation().distanceToSqr(point) < .0001;
    }
    private static HitResult trace(Level level, Vec3 start, Vec3 end, HitResult original) {
        var stop=original.getType()==Type.MISS ? end : original.getLocation();
        HitResult found=BlockGetter.traverseBlocks(start,stop,level,(world,cell)->{
            var chunk = SurfaceStore.chunk(world,cell);
            if (chunk == null) return null;
            var store=SurfaceStore.find(chunk);
            boolean support=chunk.getBlockState(cell).is(Tabletop.SUPPORTS);
            BlockHitResult best=null;
            if (store!=null) {
                best=at(chunk,cell,start,end,null);
                best=at(chunk,cell.below(),start,end,best);
                if (support)best=at(chunk,cell.above(),start,end,best);
            }
            // An appliance may project downwards into the table's cell.
            if (support) {
                var above=cell.above(); var state=chunk.getBlockState(above);
                if (Tabletop.isDevice(state)) {
                    var hit=state.getShape(world,above).clip(start,end,above);
                    if (hit!=null && nearer(hit,best,start)) best=hit;
                }
            }
            return best!=null && best.getLocation().distanceToSqr(start)<stop.distanceToSqr(start)+1e-9 ? best : null;
        },l->null);
        return found==null ? original : found;
    }
    private static boolean nearer(BlockHitResult hit,BlockHitResult best,Vec3 start) {
        return best==null || start.distanceToSqr(hit.getLocation())<start.distanceToSqr(best.getLocation());
    }
    private static BlockHitResult at(net.minecraft.world.level.chunk.LevelChunk level,BlockPos pos,Vec3 from,Vec3 to,BlockHitResult best) {
        var state=level.getBlockState(pos);
        if (!Tabletop.isTable(state) || HomeSurfaces.sealed(state)) return best;
        var tray=SurfaceStore.read(level,pos,state);
        if (tray==null) return best;
        for (var part:tray.geometry(state,level,pos).parts()) {
            var hit=part.outline().clip(from,to,pos);
            if (hit!=null && nearer(hit,best,from)) best=new SurfaceTarget(hit,pos,part,tray.revision);
        }
        return best;
    }
}
