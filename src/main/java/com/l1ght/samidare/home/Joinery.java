package com.l1ght.samidare.home;

import com.l1ght.samidare.block.Shape;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.*;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.*;
import static com.l1ght.samidare.home.LinePorts.*;
import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

/** A local section, never a saved property. Bits follow SOUTH, WEST, NORTH, EAST in model space. */
public final class Joinery {
    public static final int FRONT=1, LEFT=2, BACK=4, RIGHT=8, UP=16, DOWN=32, SIDES=10, DEPTH=5;
    public static final int SPECIAL=64, END_SHIFT=8;
    private static final Set<String> STRUCTURE=Set.of("district_mullion","district_i_column","district_metal_lintel",
            "district_shutter_guide","district_gas_pipe","district_partition","district_meeting_glass",
            "district_queue_post","district_caution_line","district_cable_tray","district_joint_strip",
            "district_flanged_pipe","district_pipe_riser","district_ceiling_track",ROLLER,SUSHI);
    private static final Set<String> ROWS=Set.of("district_cinema_chair","district_boardroom","district_pallet_rack",
            "district_cubicle","district_net_cafe","district_freezer_island","district_produce_bin","district_deli_case",
            "district_stock_rack","district_drugstore_shelf","district_sneaker_wall","district_clothing_rail",
            "district_bakery_rack","district_record_bin","district_bottle_shelf","district_reading_desk",
            "district_window_seat","district_reception","district_info_counter","district_coffee_bar","district_pickup_counter",
            "district_single_range","district_chilled_counter","district_ramen_table",
            "district_ramen_bar","district_four_hob","district_wok_range","district_noodle_boiler",
            "district_scullery","district_prep_bench","district_cold_bench","district_rain_guard","district_plant_screen",
            "district_dock_canopy","district_rib_panel","district_formwork","district_solar_shelf","district_sun_blade",
            "district_poster_wall","district_maintenance_rail","district_cove_light","kitchen_wall_cupboard",
            "glazed_cupboard","open_kitchen_shelves","fridge_surround","wardrobe","drawer_chest","picture_rail",
            "shower_curtain","folding_room_divider");
    private static final Set<String> OTHER=Set.of("district_rail_spot","district_glass_arcade","district_landing","district_mall_escalator",
            "district_skywalk_frame","district_shop_crane","district_hoist_hook");
    private Joinery() {}
    public static boolean managed(String id) { return STRUCTURE.contains(id)||ROWS.contains(id)||OTHER.contains(id); }
    public static boolean shaped(String id) { return STRUCTURE.contains(id); }
    private static String profile(String id) {
        return switch(id) {
            case "district_coffee_bar","district_pickup_counter" -> "bar";
            case "district_single_range","district_chilled_counter","district_four_hob","district_wok_range","district_noodle_boiler",
                 "district_scullery","district_prep_bench","district_cold_bench" -> "kitchen";
            case "kitchen_wall_cupboard","glazed_cupboard","open_kitchen_shelves","fridge_surround" -> "cupboard";
            default -> id;
        };
    }
    private static boolean parallel(BlockState n,Direction d) {
        return n!=null && n.hasProperty(FACING) && n.getValue(FACING).getAxis()!=d.getAxis();
    }
    private static boolean steam(String n) {return n.equals("district_pipe_riser") || n.equals("district_flanged_pipe") || n.equals("district_pipe_elbow");}
    private static boolean track(String n) {return n.equals("district_ceiling_track")||n.equals("district_rail_spot");}
    private static int row(BlockGetter l,BlockPos p,BlockState s,HomeBlock b,Direction f) {
        int mask=0;
        for(int i=1;i<4;i+=2) {
            var q=p.relative(Direction.from2DDataValue(i+f.get2DDataValue()));
            var n=read(l,q);
            if(n==null || !(n.getBlock() instanceof HomeBlock other) || n.getValue(FACING)!=f
                    || !profile(b.id).equals(profile(other.id)) || b.cell(s)[1]!=other.cell(n)[1]
                    || b.cell(s)[2]!=other.cell(n)[2] || (b==other && b.anchorPos(s,p).equals(other.anchorPos(n,q)))) continue;
            mask|=1<<i;
            if(b!=other) mask|=(1<<i)<<END_SHIFT;
        }
        if(b.id.equals("district_boardroom")) for(int i=0;i<4;i+=2) {
            var n=read(l,p.relative(i==0?f:f.getOpposite()));
            if(n!=null && n.is(b) && n.getValue(FACING)==f && b.cell(s)[0]==b.cell(n)[0]) mask|=1<<i;
        }
        return mask;
    }
    public static int layout(BlockGetter l,BlockPos p,BlockState s) {
        if(!(s.getBlock() instanceof HomeBlock b) || !managed(b.id)) return 0;
        String key=b.id;
        var f=s.getValue(FACING);
        if(ROWS.contains(key))return row(l,p,s,b,f);
        if(key.equals("district_metal_lintel")) {
            var n=read(l,p.below());
            return id(n).equals("district_steel_jamb") && n.getValue(FACING)==f && ((HomeBlock)n.getBlock()).cell(n)[1]==1 ? DOWN:0;
        }
        if(key.equals("district_mall_escalator")) {
            var lower=read(l,p.relative(f).below());
            return lower!=null && lower.is(b) && lower.getValue(FACING)==f
                    && b.cell(lower)[0]==b.cell(s)[0] ? DOWN : 0;
        }
        if(key.equals("district_landing")) {
            var q=p.relative(f);
            var high=read(l,q.below());var low=read(l,q);
            if(id(high).equals("district_mall_escalator") && high.getValue(FACING)==f
                    && ((HomeBlock)high.getBlock()).cell(high)[0]==b.cell(s)[0])return UP;
            if(id(low).equals("district_mall_escalator") && low.getValue(FACING)==f.getOpposite()
                    && ((HomeBlock)low.getBlock()).cell(low)[0]+b.cell(s)[0]==1)return DOWN;
            return 0;
        }
        if(key.equals("district_shop_crane")) {
            String below=id(read(l,p.below()));return below.equals("district_chain_drop")||below.equals("district_hoist_hook")?DOWN:0;
        }
        if(key.equals("district_hoist_hook")) return id(read(l,p.above())).equals("district_chain_drop")?UP:0;
        int mask=0;
        int ports=path(key)?ports(l,p,s):0;
        for(int i=0;i<4;i++) {
            int side=1<<i;
            var d=Direction.from2DDataValue(i+f.get2DDataValue());
            boolean axial=(side&SIDES)!=0;
            var n=read(l,p.relative(d));
            String next=id(n);
            if(path(key)) {
                if(has(ports,d)) {
                    mask|=side;
                    if(ROLLER.equals(key) && n!=null && beltEnd.test(n,d.getOpposite()))mask|=side<<END_SHIFT;
                }
                continue;
            }
            if(n==null)continue;
            switch(key) {
                case "district_mullion" -> { if(axial && next.equals("district_transom_bar") && n.getValue(FACING)==f)mask|=side; }
                case "district_i_column" -> {
                    if(parallel(n,d)) {
                        if(next.equals("district_i_beam"))mask|=side;
                        if(next.equals("district_cross_brace"))mask|=side<<END_SHIFT;
                    }
                }
                case "district_shutter_guide" -> { if(axial && (next.equals("district_window_shutter") || next.equals("district_arcade_shutter")) && n.getValue(FACING)==f)mask|=side; }
                case "district_gas_pipe" -> { if(axial && next.equals(key) && n.getValue(FACING)==f)mask|=side; }
                case "district_glass_arcade","district_skywalk_frame" -> {
                    if(!axial && next.equals(key) && n.getValue(FACING)==f && b.cell(s)[0]==b.cell(n)[0] && b.cell(s)[1]==b.cell(n)[1])mask|=side;
                }
                case "district_pipe_riser","district_flanged_pipe" -> {
                    if(steam(next) && (next.equals("district_flanged_pipe")&&parallel(n,d)
                            || next.equals("district_pipe_elbow")&&n.getValue(FACING).getClockWise()==d.getOpposite()
                            || next.equals("district_pipe_riser")&&axial&&key.equals("district_flanged_pipe")))mask|=side;
                }
                case "district_rail_spot","district_ceiling_track" -> { if(track(next)&&(axial||parallel(n,d)))mask|=side; }
                case "district_partition","district_meeting_glass" -> {
                    if(next.equals(key) && b.cell(s)[1]==b.cell(n)[1] && (axial||parallel(n,d)))mask|=side;
                }
                case "district_queue_post","district_caution_line","district_joint_strip","district_cable_tray" -> {
                    if(next.equals(key) && (axial||parallel(n,d)))mask|=side;
                }
            }
        }
        if(key.equals("district_gas_pipe")) {
            var top=read(l,p.above());var bottom=read(l,p.below());
            if((id(top).equals(key)||id(top).equals("district_gas_cock"))&&top.getValue(FACING)==f)mask|=UP;
            if((id(bottom).equals(key)||id(bottom).equals("district_gas_cock"))&&bottom.getValue(FACING)==f)mask|=DOWN;
            if(id(bottom).equals("district_gas_meter")&&bottom.getValue(FACING)==f)mask|=SPECIAL;
        }
        if(key.equals("district_flanged_pipe")) {
            String upper=id(read(l,p.above())),lower=id(read(l,p.below()));
            if(upper.equals("district_pipe_riser"))mask|=UP;
            if(lower.equals("district_pipe_riser")||lower.equals("district_pipe_elbow"))mask|=DOWN;
        }
        if(key.equals("district_glass_arcade"))return DEPTH^mask; // exposed portals
        return mask;
    }

    private record Outline(BlockState state,int mask) {}
    private static final Map<Outline,VoxelShape> OUTLINES=new ConcurrentHashMap<>();
    public static VoxelShape outline(BlockState s,int mask,VoxelShape base) {
        String name=id(s);
        if(mask==0 && !name.equals("district_queue_post"))return base;
        return OUTLINES.computeIfAbsent(new Outline(s,mask),k->make(s,name,mask,base));
    }
    private static VoxelShape make(BlockState s,String name,int m,VoxelShape base) {
        int sides=m&15;
        var boxes=new ArrayList<double[]>();boolean keep=true;
        switch(name) {
            case "district_mullion" -> boxes.add(Shape.b((m&LEFT)!=0?0:7,6.5,4,(m&RIGHT)!=0?16:9,9.5,10));
            case "district_metal_lintel" -> boxes.add(Shape.b(4,0,5,10,10,12));
            case "district_shutter_guide" -> boxes.add(Shape.b((m&LEFT)!=0?0:6,0,5,(m&RIGHT)!=0?16:10,16,8));
            case "district_gas_pipe" -> {
                if((m&(SIDES|SPECIAL))==0)return base;
                keep=false; boxes.add(Shape.b(6,6,0,10,10,5));
                if((m&SPECIAL)!=0)boxes.add(Shape.b(4,0,1,9,8,4));
                if((m&UP)!=0 || (m&SIDES)==0)boxes.add(Shape.b(7,8,2,9,16,4));
                if((m&DOWN)!=0)boxes.add(Shape.b(7,0,2,9,8,4));
                if((m&SIDES)!=0)boxes.add(Shape.b((m&LEFT)!=0?0:7,7,2,(m&RIGHT)!=0?16:9,9,4));
            }
            default -> {
                double w,y,h;
                switch(name) {
                    case "district_i_column" -> {sides|=m>>END_SHIFT; w=6;y=(m>>END_SHIFT)>0?0:2;h=16-y;}
                    case "district_queue_post" -> {keep=false;boxes.add(Shape.b(5,0,5,11,2,11)); boxes.add(Shape.b(6.5,2,6.5,9.5,16,9.5));w=1;y=13;h=16;}
                    case "district_partition","district_meeting_glass" -> {w=1;y=0;h=16;}
                    case "district_caution_line" -> {keep=false;w=.5;y=8;h=11;}
                    case "district_joint_strip" -> {keep=false;w=3;y=0;h=.5;}
                    case "district_ceiling_track" -> {keep=false;w=2;y=13;h=16;}
                    case "district_cable_tray" -> {keep=false;w=6;y=10;h=13;}
                    case "district_pipe_riser","district_flanged_pipe" -> {
                        w=4;y=4;h=12;
                        if((m&UP)!=0)boxes.add(Shape.b(4,8,4,12,16,12));
                        if((m&DOWN)!=0)boxes.add(Shape.b(4,0,4,12,8,12));
                    }
                    case ROLLER,SUSHI -> {w=7;y=0;h=11.5;keep=!corner(sides);}
                    default -> {return base;}
                }
                if(!keep && Integer.bitCount(sides)==1 && !name.equals("district_queue_post"))return base;
                for(int i=0;i<4;i++)if((sides&(1<<i))!=0) {
                    int dir=1<<i;
                    boxes.add(Shape.b(dir==LEFT?0:8-w,y,dir==BACK?0:8-w,dir==RIGHT?16:8+w,h,dir==FRONT?16:8+w));
                    if(((m>>END_SHIFT)&dir)!=0 && ROLLER.equals(name))boxes.add(Shape.b(dir==LEFT?0:dir==RIGHT?12:2,11,dir==BACK?0:dir==FRONT?12:2,dir==LEFT?4:dir==RIGHT?16:14,13,dir==BACK?4:dir==FRONT?16:14));
                }
            }
        }
        if(boxes.isEmpty())return base;
        var joint=Shape.unclipped(boxes.toArray(double[][]::new),s.getValue(FACING).getOpposite());
        return keep?Shapes.or(base,joint):joint;
    }
}
