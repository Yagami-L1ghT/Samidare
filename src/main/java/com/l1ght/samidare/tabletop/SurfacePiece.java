package com.l1ght.samidare.tabletop;

import com.l1ght.samidare.block.Shape;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.BooleanOp;

/** x,z are the model's pivot on a 32-step grid, not the centre of its bounding box. */
public record SurfacePiece(String id, int x, int z, int turn, int view, String number, int slot) {
    public SurfacePiece(String id,int x,int z,int turn,int view,String number) { this(id,x,z,turn,view,number,0); }
    public SurfacePiece slot(int slot) {return new SurfacePiece(id,x,z,turn,view,number,slot);}
    public SurfacePiece view(int next) {return new SurfacePiece(id,x,z,turn,next,number,slot);}
    public Tabletop.Family family() { return Tabletop.FAMILIES.get(id); }
    public boolean soda() { return id.equals(Tabletop.SODA); }
    public boolean known() {
        if (slot<0 || slot>3 || x<0 || x>32 || z<0 || z>32 || turn<0 || turn>7 || view<0) return false;
        var f = family();
        return soda() ? view==0 && number.isEmpty() : f!=null && !f.furniture() && view<f.views().size() && (f.sign() ? validNumber(number) : number.isEmpty());
    }
    public static boolean validNumber(String text) {
        return text != null && text.length()>=1 && text.length()<=2 && text.chars().allMatch(c -> c>='0' && c<='9');
    }
    // Preserve the four saved quarter turns verbatim. Bit 2 adds a clockwise half-step.
    public boolean diagonal() { return (turn & 4) != 0; }
    public Direction facing() { return Direction.from2DDataValue((turn+2)&3); }
    public static SurfacePiece at(String id, int x, int z, Direction facing) {
        return new SurfacePiece(id, x, z, Shape.rotY(facing)/90, 0, id.equals("tabletop_table_number")?"17":"");
    }
    public SurfacePiece rotate() { return new SurfacePiece(id, x, z, diagonal() ? (turn+1)&3 : turn|4, view, number,slot); }
    public SurfacePiece edit(String text) { return new SurfacePiece(id,x,z,turn,view,text,slot); }
    public SurfacePiece use(Vec3 point) {
        if (soda() || family().views().size()==1) return this;
        Vec3 local = SurfaceGeometry.unrotate(point.scale(16).add(8-x*.5,0,8-z*.5), facing());
        if (diagonal()) {
            double x=local.x-8, z=local.z-8;
            local=new Vec3(8+(x+z)*DIAGONAL,local.y,8+(z-x)*DIAGONAL);
        }
        if (family().kind().equals("home") || family().kind().equals("mount_only")) return view(HomeSurfaces.use(this,local));
        int next = switch (family().kind()) {
            case "calendar", "textbook" -> Math.floorMod(view + (local.x>8 ? -1 : 1), family().views().size());
            case "bunko" -> view>=2 ? view-2 : Math.abs(local.x-8)<.65 ? view+2 : 1-view;
            default -> (view+1)%family().views().size();
        };
        return new SurfacePiece(id,x,z,turn,next,number,slot);
    }
    static double[] bounds(Tabletop.View v) {
        var lo=v.bounds()[0]; var hi=v.bounds()[1];
        return new double[]{lo[0],0,lo[2],hi[0],hi[1]-lo[1],hi[2]};
    }
    public double base() { return soda()?0:family().view(view).bounds()[0][1]; }
    // The key space is finite: only catalog views, eight rotations and two shape types.
    // Coordinates, labels, levels and user-provided content never enter this cache.
    private record Form(String id,int view,int turn,boolean outline) {}
    private static final java.util.concurrent.ConcurrentMap<Form,VoxelShape> FORMS = new java.util.concurrent.ConcurrentHashMap<>();
    private VoxelShape origin(boolean outline) {
        var form = new Form(id,view,turn,outline);
        var shape = FORMS.get(form);
        return shape != null ? shape : FORMS.computeIfAbsent(form,key -> build(key.outline));
    }
    public VoxelShape shape(double height, boolean outline) {
        return origin(outline).move((x-16)/32d,height/16d,(z-16)/32d);
    }
    // Preserve the original non-solid glass, and keep thin leaves/pencil tips easy to target.
    private VoxelShape build(boolean outline) {
        double[][] boxes;
        if (soda()) boxes = new double[][]{{6.25,0,6.25,9.75,4.5,9.75},{7.5,4.5,7.3,10.3,5.8,8.2}};
        else {
            var box = bounds(family().view(view));
            if (outline) box[4]=Math.max(.625,box[4]);
            boxes = switch (family().kind()) {
                case "home" -> id.equals("shoe_box") && view%4!=0 ? new double[][]{
                    {4.5,0,4.5,11.5,3.25,11.5},{4.5,3.25,4.5,11.5,10.5,5}}:new double[][]{box};
                case "coffee" -> new double[][]{{6.5,0,6.5,9.5,3,9.5},{5.25,.45,7.45,6.5,2.6,8.55}};
                case "table_number" -> new double[][]{{6,0,7.25,10,.5,8.75},{6.25,.5,7.75,9.75,3.25,8.25}};
                default -> new double[][]{box};
            };
        }
        var cardinal=Shape.unclipped(boxes,facing());
        if (!diagonal()) return cardinal;
        var rotated=Shapes.empty();
        for (var box:cardinal.toAabbs()) rotated=Shapes.joinUnoptimized(rotated,diagonalBox(box),BooleanOp.OR);
        return rotated.optimize();
    }
    private static final double DIAGONAL=Math.sqrt(.5);
    // Slice the rotated rectangle along Z. Each strip encloses its exact section,
    // including the extremal corners. Built once per cached form, never per tick.
    private static VoxelShape diagonalBox(AABB box) {
        double a=(box.minX-.5)*DIAGONAL, b=(box.maxX-.5)*DIAGONAL;
        double c=(box.minZ-.5)*DIAGONAL, d=(box.maxZ-.5)*DIAGONAL;
        double lo=a+c, hi=b+d;
        int count=Math.clamp((int)Math.ceil((hi-lo)*24),4,12);
        var result=Shapes.empty();
        for (int i=0;i<count;i++) {
            double z0=lo+(hi-lo)*i/count, z1=lo+(hi-lo)*(i+1)/count;
            double x0=Math.max(a-d,Math.max(2*a-z1,z0-2*d));
            double x1=Math.min(b-c,Math.min(2*b-z0,z1-2*c));
            var strip=Shapes.box(.5+x0,box.minY,.5+z0,.5+x1,box.maxY,.5+z1);
            result=Shapes.joinUnoptimized(result,strip,BooleanOp.OR);
        }
        return result;
    }
    public AABB footprint() { return origin(false).bounds().move((x-16)/32d,0,(z-16)/32d); }
    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putString("id",id); tag.putByte("x",(byte)x); tag.putByte("z",(byte)z);
        tag.putByte("turn",(byte)turn); tag.putByte("view",(byte)view);
        if (slot!=0) tag.putByte("shelf",(byte)slot);
        if (known() && !soda()) tag.putString("model",family().view(view).model());
        if (!number.isEmpty()) tag.putString("number",number);
        return tag;
    }
    static SurfacePiece load(CompoundTag tag) {
        String id = tag.getStringOr("id", "");
        int view = tag.getByteOr("view", (byte) 0);
        var family = Tabletop.FAMILIES.get(id);
        // The original index is still accepted for saves made before stable view keys.
        if (family != null && tag.contains("model")) {
            var model = tag.getStringOr("model", "");
            view = -1;
            for (int i=0;i<family.views().size();i++) if (family.view(i).model().equals(model)) { view=i; break; }
        }
        return new SurfacePiece(id,tag.getByteOr("x", (byte) 0),tag.getByteOr("z", (byte) 0),tag.getByteOr("turn", (byte) 0),view,tag.getStringOr("number", ""),tag.getByteOr("shelf", (byte) 0));
    }
}
