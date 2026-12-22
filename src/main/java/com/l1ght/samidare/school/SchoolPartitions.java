package com.l1ght.samidare.school;

import com.l1ght.samidare.block.BuildingDoorBlock;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.school.SchoolCatalog.Action;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

/** Four jamb contacts, not four lists of neighbour states. Never look at another panel's pose. */
final class SchoolPartitions {
    // In clockwise order from SOUTH: 0 empty, 1 centre, 2 offset clockwise, 3 offset anticlockwise.
    // The resource compiler folds rotations into FACING. IDs 0..3 remain the standalone 0.1.7 finishes.
    private static final int[] MODES=new int[256];
    private static final int[] CONTACTS=new int[256];
    static {
        var names=SchoolCatalog.ALL.get("washroom_partition").modes();
        for (int m=4;m<names.size();m++) {
            int key=Integer.parseInt(names.get(m).substring("join_".length()));
            MODES[key]=m;
            CONTACTS[m]=key;
        }
    }

    private static int contact(SchoolBlock panel, int row, Direction side, BlockState other) {
        if (other.is(panel)) return panel.part(other)==row ? 1 : 0;
        Direction offset;
        if (other.getBlock() instanceof SchoolBlock door && door.spec.action()==Action.STALL && door.part(other)==row) {
            offset=other.getValue(FACING).getOpposite(); // Stall frame: z=2 in its south-facing cell.
        } else if (other.getBlock() instanceof BuildingDoorBlock && MultiBlock.rowOf(other)==row
                && other.is(SamidareContent.BLOCKS_BY_ID.get("door_toilet").get())) {
            offset=other.getValue(FACING); // Legacy building doors use the opposite modelling convention.
        } else return 0;
        if (offset.getAxis()==side.getAxis()) return 0; // Do not obstruct the passage in front or behind.
        return offset==side.getClockWise() ? 2 : 3;
    }

    static BlockState resolve(SchoolBlock b, BlockState s, LevelReader level, BlockPos pos) {
        int key=0;
        Direction side=Direction.SOUTH;
        for (int i=0;i<4;i++,side=side.getClockWise()) {
            var adjacent=SchoolConnections.read(level,pos.relative(side));
            if (adjacent==null) return s;
            key|=contact(b,b.part(s),side,adjacent)<<(2*i);
        }
        if (key==0) return b.mode(s)<4 ? s : b.withMode(s,0);
        // A single other panel extends the line through the cell, not just to its centre.
        if ((key&0xaa)==0 && Integer.bitCount(key)==1) key|=(key<<4 | key>>4)&255;
        return orient(b,s,Direction.SOUTH,key);
    }

    private static BlockState orient(SchoolBlock b, BlockState state, Direction front, int key) {
        for (int n=0;n<4;n++) {
            if (MODES[key]!=0) return b.withMode(state,MODES[key]).setValue(FACING,front);
            key=key>>2 | (key&3)<<6;
            front=front.getClockWise();
        }
        throw new IllegalStateException("Missing partition joint " + key);
    }

    static BlockState mirror(SchoolBlock b, BlockState reflected) {
        if (b.mode(reflected)<4) return reflected;
        int key=CONTACTS[b.mode(reflected)], reversed=0;
        for (int i=0;i<4;i++) {
            int port=(key>>(2*i))&3;
            reversed|=(port>=2 ? 5-port : port)<<(2*((4-i)%4));
        }
        return orient(b,reflected,reflected.getValue(FACING),reversed);
    }
    private SchoolPartitions() {}
}
