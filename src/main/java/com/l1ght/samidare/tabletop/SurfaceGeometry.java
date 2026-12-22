package com.l1ght.samidare.tabletop;

import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.block.konbini.CounterBlock;
import com.l1ght.samidare.city.CityFixtureBlock;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** North-facing profiles in model units. The collision box is not a worktop height. */
public final class SurfaceGeometry {
    private static final Map<BlockState,Profile> PROFILES = new ConcurrentHashMap<>();
    private record Area(double x0,double z0,double x1,double z1,double height) {
        boolean holds(double a,double b,double c,double d) {
            return a>=x0-.0001 && b>=z0-.0001 && c<=x1+.0001 && d<=z1+.0001;
        }
    }
    private record Profile(Direction facing, List<Area> areas, List<Area> obstacles, boolean round) {
        double height(AABB box) {
            var a=unrotate(new Vec3(box.minX*16,0,box.minZ*16),facing);
            var b=unrotate(new Vec3(box.maxX*16,0,box.maxZ*16),facing);
            double x0=Math.min(a.x,b.x), z0=Math.min(a.z,b.z), x1=Math.max(a.x,b.x), z1=Math.max(a.z,b.z);
            if (round && Math.hypot(Math.max(8-x0,x1-8),Math.max(8-z0,z1-8))>7.55) return -1;
            for (Area o : obstacles) if (x1>o.x0 && x0<o.x1 && z1>o.z0 && z0<o.z1) return -1;
            for (Area area : areas) if (area.holds(x0,z0,x1,z1)) return area.height;
            return -1;
        }
    }
    private static Area area(double x0,double z0,double x1,double z1,double top) { return new Area(x0,z0,x1,z1,top); }
    private static Area avoid(double x0,double z0,double x1,double z1) { return area(x0,z0,x1,z1,0); }
    public static Vec3 unrotate(Vec3 p, Direction facing) {
        return switch (facing) {
            case EAST -> new Vec3(p.z,p.y,16-p.x);
            case SOUTH -> new Vec3(16-p.x,p.y,16-p.z);
            case WEST -> new Vec3(16-p.z,p.y,p.x);
            default -> p;
        };
    }
    private static Direction front(BlockState s) {
        return s.hasProperty(Props.CONN6) ? CounterBlock.modelFacing(s) : s.getValue(HorizontalDirectionalBlock.FACING);
    }
    private static Profile profile(BlockState s) {
        String id=Tabletop.id(s);
        var f=Tabletop.FAMILIES.get(id);
        var dir=front(s);
        if (s.getBlock() instanceof com.l1ght.samidare.home.HomeBlock home) {
            var bounds=HomeSurfaces.top(home,s);
            var areas=bounds==null ? List.<Area>of() : List.of(area(bounds[0],bounds[1],bounds[2],bounds[3],bounds[4]));
            return new Profile(dir.getOpposite(),areas,List.of(),false);
        }
        if (id.equals("school_wall_hook") || id.equals("balcony_clothes_rack"))return new Profile(dir,List.of(),List.of(),false);
        if (s.getBlock() instanceof com.l1ght.samidare.school.SchoolBlock school) {
            // School meshes face +Z, unlike the original worktops. Clip the playing area
            // per cell; the two strips alongside the centre net never become one plane.
            var areas = java.util.Arrays.stream(school.surfaces(s))
                    .map(a -> area(a[0],a[1],a[2],a[3],a[4])).toList();
            return new Profile(dir.getOpposite(),areas,List.of(),false);
        }
        if (f!=null) {
            var b=f.view(0).bounds();
            return new Profile(dir,List.of(area(b[0][0],b[0][2],b[1][0],b[1][2],f.top())),List.of(),false);
        }
        int part=s.getBlock() instanceof CityFixtureBlock city ? city.part(s) : 0;
        boolean west=(part&1)==0, north=part<2;
        var areas = switch (id) {
            case "coffee_table", "coffee_table_display" -> List.of(area(1,2.5,15,13.5,id.equals("coffee_table")?6.4:16));
            case "kotatsu_table" -> List.of(area(west?3:0,north?4:0,west?16:13,north?16:12,10.5));
            case "dining_table" -> List.of(area(.5,.5,15.5,15.5,16));
            case "folding_table" -> List.of(area(.2,1,15.8,15,16));
            case "round_table" -> List.of(area(.4,.4,15.6,15.6,16));
            case "office_desk" -> List.of(area(0,.4,16,16,16));
            case "meeting_table" -> List.of(area(.4,1,15.6,15,15.9));
            case "school_student_desk", "school_student_desk_storage" -> List.of(area(1,2,15,14,16));
            case "school_lab_bench" -> List.of(west ? area(.4,2,16,15.6,16):area(0,2,7.5,15,16));
            case "konbini_counter" -> List.of(area(.5,.5,15.5,15.5,16));
            case "restaurant_bar_counter" -> switch (s.getValue(Props.CONN6)) {
                case OUTER, OUTER_FLIP -> List.of(area(0,.5,15.5,10,13.8),area(6,.5,15.5,16,13.8),area(0,10,6,16,16));
                case INNER, INNER_FLIP -> List.of(area(.5,.5,10,10,13.8),area(0,10,16,16,16),area(10,0,16,16,16));
                default -> List.of(area(0,.5,16,10,13.8), area(0,10,16,16,16));
            };
            case "koban_reception_counter" -> List.of(area(.2,.4,15.8,12.6,13.4),area(.6,12.6,15.4,15,16));
            case "kitchen_base_cabinet" -> List.of(area(0,1.4,16,15.4,15.7));
            case "genkan_shoe_cabinet" -> List.of(area(0,3.42,16,16,15.6));
            case "park_table" -> List.of(area(1.25,1.55,14.75,14.3,15.88));
            case "park_picnic_table" -> List.of(area(west?.56:0,north?10.44:0,west?16:15.44,north?16:5.56,16));
            case "laundry_folding_table" -> List.of(area(.34,1.12,15.66,14.88,16));
            case "aero_bar" -> List.of(area(3,1,13,13,16));
            case "aero_bar_corner" -> List.of(area(0,1,11,13,16));
            default -> List.<Area>of();
        };
        var obstacles = switch (id) {
            case "meeting_table" -> List.of(avoid(7,7.2,9,8.8));
            case "koban_reception_counter" -> List.of(avoid(11.9,1.9,13.7,3.7));
            case "park_table" -> List.of(avoid(2.1,1.9,2.7,14.3),avoid(13.3,1.9,13.9,14.3));
            default -> List.<Area>of();
        };
        return new Profile(dir,areas,obstacles,id.equals("round_table"));
    }
    public static double height(BlockState state,AABB bounds) {
        return PROFILES.computeIfAbsent(state,SurfaceGeometry::profile).height(bounds);
    }
    // The working shelf on these counters is below the old full-height selection box.
    public static VoxelShape worktop(BlockState s, VoxelShape base) {
        String id=Tabletop.id(s);
        if (id.equals("restaurant_bar_counter")) {
            double[][] b = switch (s.getValue(Props.CONN6)) {
                case OUTER, OUTER_FLIP -> new double[][]{{0,0,.5,15.5,13.8,10.5},{5.5,0,10.5,15.5,13.8,16},{0,0,10,6,16,16}};
                case INNER, INNER_FLIP -> new double[][]{{0,0,.5,16,13.8,16},{0,13.8,10,16,16,16},{10,13.8,0,16,16,10}};
                default -> new double[][]{{0,0,.5,16,13.8,16},{0,13.8,10,16,16,16}};
            };
            return Shape.unclipped(b,front(s));
        }
        if (id.equals("koban_reception_counter")) return Shape.unclipped(new double[][]{
                {.2,0,.4,15.8,13.4,15.6},{.6,13.4,12.6,15.4,16,15},{12,13.4,2,13.6,14.3,3.6}},front(s));
        return base;
    }
    private SurfaceGeometry() {}
}
