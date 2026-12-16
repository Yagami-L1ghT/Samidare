package com.l1ght.samidare.school;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import static com.l1ght.samidare.school.SchoolConnections.read;
import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

/** Each column retains its draw direction and whether it starts a panel. No global group IDs. */
final class SchoolCurtains {
    private static final int SIDE = 15, OPEN = 8, TIE = 12, RAIL = 13, MAX = 256;
    private static int side(int m) { return m / SIDE * SIDE; }
    private static boolean root(int m) { int i=m%SIDE; return i<4 || i>=OPEN && i<=TIE; }
    private static boolean drawn(int m) { return m%SIDE>=OPEN; }
    private static Direction extend(BlockState s, int m) {
        return side(m)==0 ? s.getValue(FACING).getCounterClockWise() : s.getValue(FACING).getClockWise();
    }
    private static boolean same(SchoolBlock b, BlockState s, BlockState next) {
        return next!=null && next.is(b) && next.getValue(FACING)==s.getValue(FACING) && side(b.mode(next))==side(b.mode(s));
    }
    private static boolean linked(SchoolBlock b, BlockState s, Direction d, BlockState next) {
        if (!same(b,s,next)) return false;
        int m=b.mode(s);
        if (d.getAxis().isVertical()) return root(m)==root(b.mode(next));
        return d==extend(s,m) ? !root(b.mode(next)) : !root(m);
    }
    static BlockState place(SchoolBlock b, BlockState s, BlockPlaceContext c, BlockPos previous, boolean right) {
        int m=right ? SIDE : 0;
        var old=read(c.getLevel(),previous);
        if (!c.isSecondaryUseActive() && old!=null && old.is(b)) {
            int other=b.mode(old);
            boolean vertical=c.getClickedFace().getAxis().isVertical();
            if (vertical || c.getClickedFace()==extend(old,other)) {
                boolean start=vertical && root(other);
                m=side(other)+(drawn(other) ? (start ? OPEN : RAIL) : (start ? 0 : 4));
            }
        }
        return trim(b,b.withMode(s,m),c.getLevel(),c.getClickedPos());
    }
    static BlockState trim(SchoolBlock b, BlockState s, LevelReader level, BlockPos pos) {
        int m=b.mode(s);
        var prev=read(level,pos.relative(extend(s,m).getOpposite()));
        if (!root(m) && prev!=null && !same(b,s,prev)) {
            m=side(m)+(drawn(m) ? OPEN : 0);
            s=b.withMode(s,m);
        }
        boolean up=linked(b,s,Direction.UP,read(level,pos.above()));
        boolean down=linked(b,s,Direction.DOWN,read(level,pos.below()));
        int hem=up ? (down ? 2 : 3) : (down ? 1 : 0);
        int next;
        if (!drawn(m)) next=(root(m) ? 0 : 4)+hem;
        else if (!root(m)) next=up ? RAIL+1 : RAIL;
        else next=hem==2 && !linked(b,s,Direction.DOWN,read(level,pos.below(2))) ? TIE : OPEN+hem;
        return b.withMode(s,side(m)+next);
    }
    static boolean toggle(SchoolBlock b, ServerLevel level, BlockPos start, BlockState origin, Player player) {
        var visit=new ArrayDeque<BlockPos>();
        var group=new LinkedHashMap<BlockPos,BlockState>();
        visit.add(start); group.put(start,origin);
        var across=extend(origin,b.mode(origin));
        Direction[] steps={Direction.UP,Direction.DOWN,across,across.getOpposite()};
        while (!visit.isEmpty()) {
            var pos=visit.remove();
            if (group.size()>MAX || !level.mayInteract(player,pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
            var s=group.get(pos);
            for (var d : steps) {
                if (d==across.getOpposite() && root(b.mode(s))) continue;
                var q=pos.relative(d);
                if (group.containsKey(q)) continue;
                var next=read(level,q);
                if (next==null) return false;
                if (linked(b,s,d,next)) { group.put(q,next); visit.add(q); }
            }
        }
        boolean open=!drawn(b.mode(origin));
        // Geometry changes only; do not cascade neighbour updates through the middle of a panel.
        for (var entry : group.entrySet()) {
            var s=entry.getValue(); int m=b.mode(s);
            int target=side(m)+(open ? (root(m) ? OPEN : RAIL) : (root(m) ? 0 : 4));
            var next=trim(b,b.withMode(s,target),level,entry.getKey());
            level.setBlock(entry.getKey(),next,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        return true;
    }
    private SchoolCurtains() {}
}
