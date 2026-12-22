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
        if (action==Action.WINDOW && b.pose(s).equals("vent")) return s;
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
            case WINDOW -> b.withMode(s, segment==0 ? 0 : segment+1);
            default -> b.withMode(s,segment);
        };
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
