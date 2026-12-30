package com.l1ght.samidare.school;

import com.l1ght.samidare.school.SchoolCatalog.Action;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

/** Local adjacency only. A missing neighbouring chunk means unknown, not an exposed edge. */
final class SchoolConnections {
    // Preserve the 0.1.7 ordinals: 0..3 dry segments, 4 fountain, 5 single stream.
    static final int POUR=5;

    static BlockState read(LevelReader level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            var chunk = server.getChunkSource().getChunkNow(pos.getX()>>4, pos.getZ()>>4);
            return chunk == null ? null : chunk.getBlockState(pos);
        }
        return level.hasChunkAt(pos) ? level.getBlockState(pos) : null;
    }
    static BlockState resolve(SchoolBlock b, BlockState s, LevelReader level, BlockPos pos) {
        var action = b.spec.action();
        if (!action.connected()) return s;
        if (action==Action.TILE) return tile(b,s,level,pos);
        if (action==Action.PARTITION) return SchoolPartitions.resolve(b,s,level,pos);
        if (action==Action.WINDOW) return window(b,s,level,pos,ventOpen(b.mode(s)));
        var front=s.getValue(FACING);
        var x = front.getCounterClockWise();
        var start=b.anchorPos(s,pos);
        int width=action==Action.BARS ? 2 : 1;
        var a=read(level,start.relative(x,-1));
        var z=read(level,start.relative(x,width));
        if (a==null || z==null) return s;
        boolean left=a.is(b) && a.getValue(FACING)==front && b.spec.cells()[b.part(a)][1]==0;
        boolean right=z.is(b) && z.getValue(FACING)==front && b.spec.cells()[b.part(z)][1]==0;
        int segment = !left && !right ? 0 : !left ? 1 : right ? 2 : 3;
        return switch (action) {
            case BASIN -> b.withMode(s, (b.mode(s)>=POUR ? POUR : 0)+segment);
            case SEATS -> b.withMode(s, left && right ? 1 : 0);
            case BOARD -> b.withMode(s, b.mode(s)/4*4+segment);
            default -> b.withMode(s,segment);
        };
    }
    // Appended poses from transom.py. Each pane owns its right mullion. The
    // first pane supplies the left jamb; no horizontal rail at a vertical seam.
    static boolean ventOpen(int mode) { return mode==1 || (mode>=11 && mode<=13); }
    static boolean sameWindow(SchoolBlock b, BlockState s, BlockState other) {
        return other!=null && other.is(b) && other.getValue(FACING)==s.getValue(FACING);
    }
    static BlockState window(SchoolBlock b, BlockState s, LevelReader level, BlockPos pos, boolean open) {
        Direction axis=s.getValue(FACING).getCounterClockWise();
        var left=read(level,pos.relative(axis.getOpposite()));
        var right=read(level,pos.relative(axis));
        var above=read(level,pos.above());
        var below=read(level,pos.below());
        if (above==null || below==null) return s;
        int old=b.mode(s);
        // An unloaded neighbour is unknown. Retain its previous joint without
        // suppressing a vertical update in our own loaded column.
        boolean l=left==null ? old==3 || old==4 || old==13 || (old>=5 && old%2==0) : sameWindow(b,s,left);
        boolean r=right==null ? old==2 || old==3 : sameWindow(b,s,right);
        boolean up=sameWindow(b,s,above), down=sameWindow(b,s,below);
        if (up || down) {
            int band=up ? (down ? 7 : 5) : (open ? 11 : 9);
            return b.withMode(s,band+(l ? 1 : 0));
        }
        if (open) return b.withMode(s,l ? 13 : 1);
        return b.withMode(s,l ? (r ? 3 : 4) : (r ? 2 : 0));
    }
    private static BlockState tile(SchoolBlock b, BlockState s, LevelReader level, BlockPos pos) {
        int outside=0;
        Direction exposed=null, covered=null;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var adj=read(level,pos.relative(side));
            if (adj==null) return s;
            if (adj.is(b)) covered=side;
            else {
                outside |= 1<<side.get2DDataValue();
                exposed=side;
            }
        }
        return switch (Integer.bitCount(outside)) {
            case 0 -> b.withPose(s,"middle");
            case 1 -> b.withPose(s,"edge").setValue(FACING,exposed);
            case 2 -> {
                if ((outside & 1<<exposed.getOpposite().get2DDataValue())!=0)
                    yield b.withPose(s,"strip").setValue(FACING,exposed);
                if ((outside & 1<<exposed.getCounterClockWise().get2DDataValue())==0) exposed=exposed.getClockWise();
                yield b.withPose(s,"corner").setValue(FACING,exposed);
            }
            case 3 -> b.withPose(s,"cap").setValue(FACING,covered.getCounterClockWise());
            default -> b.withPose(s,"single");
        };
    }
    private SchoolConnections() {}
}
