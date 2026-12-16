package com.l1ght.samidare.school;

import com.l1ght.samidare.tabletop.Tabletop;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

/** The satchel lives in the adjacent cell, so a desk has no new states or inventory data. */
final class SchoolSatchel {
    private static boolean desk(BlockState s) {
        return s != null && s.hasProperty(FACING) && switch (Tabletop.id(s)) {
            case "school_student_desk", "school_student_desk_storage" -> true;
            default -> false;
        };
    }
    static BlockState attach(SchoolBlock b, BlockState s, BlockPlaceContext c, BlockPos prev) {
        var desk = SchoolConnections.read(c.getLevel(),prev);
        if (!desk(desk)) return s;
        Direction face=c.getClickedFace(), right=desk.getValue(FACING).getClockWise();
        if (face!=right && face!=right.getOpposite()) return s;
        // Old desks use the opposite zero turn from the campus kit.
        return b.withPose(s.setValue(FACING,desk.getValue(FACING).getOpposite()),face==right ? "right" : "left");
    }
    private static Direction support(SchoolBlock b, BlockState s) {
        Direction front=s.getValue(FACING);
        return b.pose(s).equals("right") ? front.getClockWise() : front.getCounterClockWise();
    }
    static boolean supported(SchoolBlock b, BlockState s, LevelReader level, BlockPos pos) {
        var other=SchoolConnections.read(level,pos.relative(support(b,s)));
        return desk(other) && other.getValue(FACING)==s.getValue(FACING).getOpposite();
    }
    static BlockState check(SchoolBlock b, BlockState s, Direction side, BlockState adjacent) {
        if (side!=support(b,s)) return s;
        return desk(adjacent) && adjacent.getValue(FACING)==s.getValue(FACING).getOpposite()
                ? s : Blocks.AIR.defaultBlockState();
    }
    private SchoolSatchel() {}
}
