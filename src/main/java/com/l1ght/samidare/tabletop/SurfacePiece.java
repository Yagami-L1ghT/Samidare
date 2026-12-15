package com.l1ght.samidare.tabletop;

import com.l1ght.samidare.block.Shape;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** x,z are the model's pivot on a 32-step grid, not the centre of its bounding box. */
public record SurfacePiece(String id, int x, int z, int turn, int view, String number) {
    public Tabletop.Family family() { return Tabletop.FAMILIES.get(id); }
    public boolean soda() { return id.equals(Tabletop.SODA); }
    public boolean known() {
        if (x<0 || x>32 || z<0 || z>32 || turn<0 || turn>3 || view<0) return false;
        var f = family();
        return soda() ? view==0 && number.isEmpty() : f!=null && !f.furniture() && view<f.views().size() && (f.sign() ? validNumber(number) : number.isEmpty());
    }
    public static boolean validNumber(String text) {
        return text != null && text.length()>=1 && text.length()<=2 && text.chars().allMatch(c -> c>='0' && c<='9');
    }
    public Direction facing() { return Direction.from2DDataValue((turn+2)&3); }
    public static SurfacePiece at(String id, int x, int z, Direction facing) {
        return new SurfacePiece(id, x, z, Shape.rotY(facing)/90, 0, id.equals("tabletop_table_number")?"17":"");
    }
    public SurfacePiece rotate() { return new SurfacePiece(id, x, z, (turn+1)&3, view, number); }
    public SurfacePiece edit(String text) { return new SurfacePiece(id,x,z,turn,view,text); }
    public SurfacePiece use(Vec3 point) {
        if (soda() || family().views().size()==1) return this;
        Vec3 local = SurfaceGeometry.unrotate(point.scale(16).add(8-x*.5,0,8-z*.5), facing());
        int next = switch (family().kind()) {
            case "calendar", "textbook" -> Math.floorMod(view + (local.x>8 ? -1 : 1), family().views().size());
            case "bunko" -> view>=2 ? view-2 : Math.abs(local.x-8)<.65 ? view+2 : 1-view;
            default -> (view+1)%family().views().size();
        };
        return new SurfacePiece(id,x,z,turn,next,number);
    }
    static double[] bounds(Tabletop.View v) {
        var lo=v.bounds()[0]; var hi=v.bounds()[1];
        return new double[]{lo[0],0,lo[2],hi[0],hi[1]-lo[1],hi[2]};
    }
    public double base() { return soda()?0:family().view(view).bounds()[0][1]; }
    // Preserve the original non-solid glass, and keep thin leaves/pencil tips easy to target.
    public VoxelShape shape(double height, boolean outline) {
        double[][] boxes;
        if (soda()) boxes = new double[][]{{6.25,0,6.25,9.75,4.5,9.75},{7.5,4.5,7.3,10.3,5.8,8.2}};
        else {
            var box = bounds(family().view(view));
            if (outline) box[4]=Math.max(.625,box[4]);
            boxes = switch (family().kind()) {
                case "coffee" -> new double[][]{{6.5,0,6.5,9.5,3,9.5},{5.25,.45,7.45,6.5,2.6,8.55}};
                case "table_number" -> new double[][]{{6,0,7.25,10,.5,8.75},{6.25,.5,7.75,9.75,3.25,8.25}};
                default -> new double[][]{box};
            };
        }
        return Shape.unclipped(boxes,facing()).move((x-16)/32d,height/16d,(z-16)/32d);
    }
    public AABB footprint() { return shape(0,false).bounds(); }
    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putString("id",id); tag.putByte("x",(byte)x); tag.putByte("z",(byte)z);
        tag.putByte("turn",(byte)turn); tag.putByte("view",(byte)view);
        if (known() && !soda()) tag.putString("model",family().view(view).model());
        if (!number.isEmpty()) tag.putString("number",number);
        return tag;
    }
    static SurfacePiece load(CompoundTag tag) {
        String id = tag.getString("id");
        int view = tag.getByte("view");
        var family = Tabletop.FAMILIES.get(id);
        // The original index is still accepted for saves made before stable view keys.
        if (family != null && tag.contains("model")) {
            var model = tag.getString("model");
            view = -1;
            for (int i=0;i<family.views().size();i++) if (family.view(i).model().equals(model)) { view=i; break; }
        }
        return new SurfacePiece(id,tag.getByte("x"),tag.getByte("z"),tag.getByte("turn"),view,tag.getString("number"));
    }
}
