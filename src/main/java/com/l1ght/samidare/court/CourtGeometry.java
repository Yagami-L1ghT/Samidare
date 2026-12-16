package com.l1ght.samidare.court;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;

/** Pure X/Z construction shared by the cursor, the authority and the terrain baker. */
public final class CourtGeometry {
    private CourtGeometry() {}
    private static final double TAU = Math.PI * 2, EPS = 1e-9;
    public static final int SPAN = 192;
    public enum Mode {
        LINE(2), ARC(3), CIRCLE(2), PARALLEL(1), ERASE(1), PRESET(0);
        public final int clicks;
        Mode(int clicks) { this.clicks = clicks; }
    }
    public record Point(double x, double z) {
        public Point plus(Point b) { return new Point(x+b.x,z+b.z); }
        public Point minus(Point b) { return new Point(x-b.x,z-b.z); }
        public Point scale(double k) { return new Point(x*k,z*k); }
        public double length() { return Math.hypot(x,z); }
        double dot(Point b) { return x*b.x+z*b.z; }
        double cross(Point b) { return x*b.z-z*b.x; }
        Point normal() { return new Point(-z,x); }
        public Point snap(int step) {
            return new Point(Math.round(x*32/step)*step/32d,Math.round(z*32/step)*step/32d);
        }
    }
    public record Cell(int x, int z) {}
    /** Straight: origin and displacement. Curved: centre, starting radius vector and signed sweep. */
    public record Path(Point origin, Point vector, double sweep) {
        public double radius() { return sweep==0 ? 0 : vector.length(); }
        boolean sameTrace(Path other) {
            if (equals(other)) return true;
            if (Math.abs(Math.abs(sweep)-Math.abs(other.sweep))>1e-7 || Math.abs(length()-other.length())>1e-7) return false;
            if (Math.abs(sweep)==TAU) return origin.minus(other.origin).length()<1e-7;
            return at(.5).minus(other.at(.5)).length()<1e-7 && (at(0).minus(other.at(0)).length()<1e-7
                    || at(0).minus(other.at(1)).length()<1e-7);
        }
        public double length() { return vector.length()*(sweep==0 ? 1 : Math.abs(sweep)); }
        public boolean valid(int width) {
            double r=vector.length(), len=length();
            return width>=1 && width<=8 && Math.abs(origin.x)<32_000_000 && Math.abs(origin.z)<32_000_000
                    && Math.abs(sweep)<=TAU && r<1_000_000 && len>=1d/32 && len<=Math.PI*SPAN
                    && (sweep==0 ? r<=SPAN : r>width/64d && (r<=SPAN/2 || Math.abs(sweep)<Math.PI && 2*r*Math.sin(Math.abs(sweep)/2)<=SPAN));
        }
        public Path offset(double gap) {
            double r=vector.length();
            if (sweep==0) return new Path(origin.plus(vector.normal().scale(gap/r)),vector,0);
            return r+gap<=0 ? null : new Path(origin,vector.scale((r+gap)/r),sweep);
        }
        public Point at(double t) {
            if (sweep==0) return origin.plus(vector.scale(t));
            if (t==1 && Math.abs(sweep)==TAU) t=0;
            return origin.plus(vector.scale(Math.cos(t*sweep))).plus(vector.normal().scale(Math.sin(t*sweep)));
        }
        public double distance(Point p) {
            Point v=p.minus(origin);
            if (sweep==0) return v.minus(vector.scale(net.minecraft.util.Mth.clamp(v.dot(vector)/vector.dot(vector),0,1))).length();
            double angle=positive(Math.signum(sweep)*Math.atan2(vector.cross(v), vector.dot(v)));
            if (angle<=Math.abs(sweep)) return Math.abs(v.length()-radius());
            return Math.min(v.minus(vector).length(),p.minus(at(1)).length());
        }
        // Bound the sagitta on the OUTER edge, including for a one-block circle.
        public int segments(int width) {
            if (sweep==0) return 1;
            double step=2*Math.acos(1-1d/(128*(radius()+width/64d)));
            return Math.max(1,(int)Math.ceil(Math.abs(sweep)/Math.min(Math.PI/8,step)));
        }
        public Map<Cell,List<List<Point>>> tiles(int width) {
            if (!valid(width)) return Map.of();
            Map<Cell,List<List<Point>>> out=new LinkedHashMap<>();
            trace(width,(x,z,piece)->out.computeIfAbsent(new Cell(x,z),k->new ArrayList<>()).add(piece.local(x,z)));
            return out;
        }
        /** Identical boundary/area tests to tiles(), without retaining polygons for the server or HUD. */
        public Set<Cell> cells(int width) {
            if (!valid(width)) return Set.of();
            var out=new LinkedHashSet<Cell>();
            trace(width,(x,z,piece)->out.add(new Cell(x,z)));
            return out;
        }
        private void trace(int width, Visitor visit) {
            double half=width/64d;
            int n=segments(width);
            var clipper=new Clipper();
            Point d=vector.normal().scale(half/vector.length());
            Point a=at(0), da=sweep==0 ? d : vector.scale(half/radius());
            for (int i=1;i<=n;i++) {
                Point b=at((double)i/n), db=sweep==0 ? d : b.minus(origin).scale(half/radius());
                clipper.split(a.minus(da),b.minus(db),b.plus(db),a.plus(da),visit);
                a=b; da=db;
            }
        }
    }
    private static double positive(double a) { return a<0 ? a+TAU : a; }
    public static Path fit(Mode mode, List<Point> points) {
        Point a=points.get(0), u=points.get(1).minus(a);
        if (u.length()<EPS) return null;
        if (mode==Mode.CIRCLE) return new Path(a,u,TAU);
        if (mode!=Mode.ARC || points.size()<3) return new Path(a,u,0);
        Point v=points.get(2).minus(a);
        if (v.length()<EPS || v.minus(u).length()<EPS) return null;
        double det=2*u.cross(v);
        if (Math.abs(det)<EPS) return new Path(a,v,0);
        Point center=u.normal().scale(v.dot(v)).minus(v.normal().scale(u.dot(u))).scale(1/det);
        Point start=center.scale(-1), end=v.minus(center);
        double sign=Math.signum(det);
        return new Path(a.plus(center), start, sign*positive(sign*Math.atan2(start.cross(end),start.dot(end))));
    }

    private static final Point EAST=new Point(1,0), SOUTH=new Point(0,1);
    private static final List<Point> SQUARE=List.of(new Point(0,0),EAST,new Point(1,1),SOUTH);
    @FunctionalInterface private interface Visitor { void accept(int x,int z,Polygon piece); }

    // Each segment is convex. Clipping a quad against four half-planes adds at most
    // four vertices. Scratch storage is local to one trace, not global or per cell.
    private static final class Polygon {
        private final double[] x=new double[8],z=new double[8];
        private int n;
        void add(double u,double v) { x[n]=u; z[n++]=v; }
        void clip(Polygon src,boolean horizontal,int boundary,int sign) {
            n=0;
            if(src.n<3) return;
            var axis=horizontal ? src.x : src.z;
            int p=src.n-1;
            double d=(axis[p]-boundary)*sign;
            for(int q=0;q<src.n;q++) {
                double e=(axis[q]-boundary)*sign;
                if(d*e<0) {
                    double t=d/(d-e);
                    add(src.x[p]+(src.x[q]-src.x[p])*t,src.z[p]+(src.z[q]-src.z[p])*t);
                }
                if(e>=0) add(src.x[q],src.z[q]);
                p=q; d=e;
            }
        }
        double area() {
            double sum=0;
            for(int i=2;i<n;i++) sum+=(x[i-1]-x[0])*(z[i]-z[0])-(z[i-1]-z[0])*(x[i]-x[0]);
            return sum*.5;
        }
        List<Point> local(int u,int v) {
            var points=new Point[n];
            for(int i=0;i<n;i++) points[i]=new Point(x[i]-u,z[i]-v);
            return List.of(points);
        }
    }
    private static final class Clipper {
        private final Polygon strip=new Polygon(),tmp=new Polygon(),column=new Polygon(),piece=new Polygon();
        void split(Point a,Point b,Point c,Point d,Visitor visit) {
            strip.n=0;
            strip.add(a.x,a.z); strip.add(b.x,b.z); strip.add(c.x,c.z); strip.add(d.x,d.z);
            if(strip.area()<0) {
                strip.n=0;
                strip.add(d.x,d.z); strip.add(c.x,c.z); strip.add(b.x,b.z); strip.add(a.x,a.z);
            }
            double min=Math.min(Math.min(a.x,b.x),Math.min(c.x,d.x));
            double max=Math.max(Math.max(a.x,b.x),Math.max(c.x,d.x));
            for(int x=(int)Math.floor(min);x<max;x++) {
                // Visit columns, not the O(length²) bounding box of a diagonal.
                tmp.clip(strip,true,x,1); column.clip(tmp,true,x+1,-1);
                if(column.n<3) continue;
                double z0=column.z[0],z1=z0;
                for(int i=1;i<column.n;i++) { z0=Math.min(z0,column.z[i]); z1=Math.max(z1,column.z[i]); }
                for(int z=(int)Math.floor(z0);z<z1;z++) {
                    tmp.clip(column,false,z,1); piece.clip(tmp,false,z+1,-1);
                    if(piece.area()>EPS) visit.accept(x,z,piece);
                }
            }
        }
    }
    /** Signed area relative to the first vertex avoids cancellation at the world border. */
    public static double area(List<Point> p) {
        double a=0;
        for(int i=2;i<p.size();i++) a+=p.get(i-1).minus(p.get(0)).cross(p.get(i).minus(p.get(0)));
        return .5*a;
    }
    private static List<Point> clip(List<Point> src,Point o,Point edge,boolean left) {
        if(src.isEmpty()) return src;
        var dst=new ArrayList<Point>(src.size()+1);
        Point p=src.get(src.size()-1);
        double d=edge.cross(p.minus(o))*(left ? 1 : -1);
        for(Point q:src) {
            double e=edge.cross(q.minus(o))*(left ? 1 : -1);
            if(d*e<0) dst.add(p.plus(q.minus(p).scale(d/(d-e))));
            if(e>=0) dst.add(q);
            p=q; d=e;
        }
        return dst;
    }
    public record Face(List<Point> polygon,boolean paint) {}
    /** Partition a top face. Each new stripe can take area only from still-unpainted polygons. */
    public static List<Face> partition(List<List<Point>> strips) {
        List<List<Point>> bare=List.of(SQUARE);
        var faces=new ArrayList<Face>();
        for(var strip:strips) {
            var rest=new ArrayList<List<Point>>();
            for(var floor:bare) {
                var inside=floor;
                int before=rest.size();
                Point a=strip.get(strip.size()-1);
                for(Point b:strip) {
                    var edge=b.minus(a); a=b;
                    if(edge.dot(edge)<1e-22) continue;
                    var outside=clip(inside,b,edge,false);
                    if(area(outside)>EPS) rest.add(outside);
                    inside=clip(inside,b,edge,true);
                    if(area(inside)<=EPS) break;
                }
                if(area(inside)>EPS) faces.add(new Face(inside,true));
                else { rest.subList(before,rest.size()).clear(); rest.add(floor); }
            }
            bare=rest;
        }
        for(var polygon:bare) faces.add(new Face(polygon,false));
        return faces;
    }
}
