package com.l1ght.samidare.tabletop;

import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.city.CityFixtureBlock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Real appliances occupy the cell above, with the same offset for casing, moving parts and hits. */
public final class SurfaceDevices {
    private static final Map<BlockState,AABB> FEET = new ConcurrentHashMap<>();
    private static AABB feet(BlockState state) {
        Direction f=state.getValue(HorizontalDirectionalBlock.FACING);
        double[] box=switch (Tabletop.id(state)) {
            case "vinyl_turntable" -> new double[]{2.5,0,2.5,13.5,1,13.5};
            case "build_laptop" -> new double[]{2.75,0,5,13.25,1,13};
            case "fan_desk" -> new double[]{4,0,4,12,1,12};
            case "desk_lamp" -> new double[]{4.8,0,3.57,11.2,1,10};
            case "television","monitor" -> new double[]{3,0,6.4,13,1,10.6};
            case "aero_aquarium" -> new double[]{1,0,3,15,1,13};
            case "aero_jellyfish_lamp" -> new double[]{2.5,0,2.5,13.5,1,13.5};
            case "konbini_register" -> new double[]{1,0,2.5,14.5,1,13.5};
            case "konbini_hot_case" -> new double[]{1.5,0,3,14.5,1,12.5};
            case "konbini_oden" -> new double[]{1,0,2,15,1,14};
            case "konbini_payment_terminal" -> new double[]{4.4,0,4,11.6,1,12};
            case "konbini_coffee_machine" -> new double[]{3,0,2.8,13,1,13.6};
            case "cafe_coffee_grinder" -> new double[]{4,0,4,12,1,12};
            case "cafe_espresso_machine", "restaurant_food_display" -> new double[]{1,0,1,15,1,15};
            default -> new double[]{1,0,2,15,1,14};
        };
        return Shape.unclipped(new double[][]{box},f).bounds();
    }
    public static double height(BlockState state, BlockState below) {
        if (!Tabletop.isDevice(state) || !Tabletop.isTable(below)) return -1;
        return SurfaceGeometry.height(below, FEET.computeIfAbsent(state,SurfaceDevices::feet));
    }
    public static double offset(BlockState state,BlockGetter level,BlockPos pos) {
        if (!Tabletop.isDevice(state)) return 0;
        double h=height(state,level.getBlockState(pos.below()));
        return h<=0?0:h/16-1;
    }
    public static VoxelShape move(BlockState state,BlockGetter level,BlockPos pos,VoxelShape base) {
        double y=offset(state,level,pos);
        return y==0?base:base.move(0,y,0);
    }
    // Only detach equipment formerly supported by a managed surface. Do not change legacy free placement elsewhere.
    static void supportChanged(net.minecraft.server.level.ServerLevel level, BlockPos pos, BlockState old, BlockState now) {
        var above = pos.above();
        var state = level.getBlockState(above);
        if (!Tabletop.isDevice(state) || height(state,old)<0) return;
        boolean supported = Tabletop.isTable(now) ? height(state,now)>0
                : now.isFaceSturdy(level,pos,Direction.UP,net.minecraft.world.level.block.SupportType.CENTER);
        if (supported && state.getBlock() instanceof CityFixtureBlock fixture) {
            var anchor = fixture.anchorPos(state,above);
            if (fixture.isComplete(level,state,anchor)) supported = fixture.hasSupport(level,anchor,state);
        }
        if (!supported) level.destroyBlock(above,true);
    }
    private SurfaceDevices() {}
}
