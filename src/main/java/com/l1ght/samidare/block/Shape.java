package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.function.IntFunction;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class Shape {
    public static double[] b(double... v) {
        return v;
    }

    public static int rotY(Direction facing) {
        return ((int) facing.toYRot() + 180) % 360;
    }

    public static VoxelShape of(double[][] boxes, Direction facing, double dx, double dy) {
        VoxelShape shape = clipped(boxes, facing, dx, dy, 0);
        return shape.isEmpty() ? Block.box(0, 0, 0, 16, 1, 16) : shape;
    }

    public static VoxelShape clipped(double[][] boxes, Direction facing, double dx, double dy, double dz) {
        return of(boxes, facing, dx, dy, dz, true);
    }

    public static VoxelShape unclipped(double[][] boxes, Direction facing) {
        return of(boxes, facing, 0, 0, 0, false);
    }

    public static double[][] inRow(double[][] boxes, int row) {
        var local = new ArrayList<double[]>();
        for (double[] box : boxes) {
            double minY = Math.max(0, box[1] - 16 * row);
            double maxY = Math.min(16, box[4] - 16 * row);
            if (minY < maxY) local.add(b(box[0], minY, box[2], box[3], maxY, box[5]));
        }
        return local.toArray(double[][]::new);
    }

    /** Intern immutable outlines once, without changing the saved indices of the parts that use them. */
    public static int[] representatives(int count, IntFunction<double[][]> boxes) {
        record Geometry(double[][] bounds, int hash) {
            @Override public int hashCode() { return hash; }
            @Override public boolean equals(Object other) {
                return other instanceof Geometry key && hash == key.hash && Arrays.deepEquals(bounds, key.bounds);
            }
        }
        var first = new HashMap<Geometry, Integer>();
        var canonical = new int[count];
        for (int i = 0; i < count; i++) {
            var bounds = boxes.apply(i);
            var key = new Geometry(bounds, Arrays.deepHashCode(bounds));
            var old = first.putIfAbsent(key, i);
            canonical[i] = old == null ? i : old;
        }
        return canonical;
    }

    private static VoxelShape of(double[][] boxes, Direction facing, double dx, double dy, double dz, boolean clip) {
        return of(boxes, facing, dx, dy, dz, clip, false);
    }

    /** Only static street outlines also used as collisions. Keep explicit and oriented paths separate. */
    public static VoxelShape streetFallback(double[][] boxes, Direction facing) {
        return of(boxes, facing, 0, 0, 0, false, boxes.length >= 16);
    }

    /** Avoid re-meshing every prefix of a dense explicit street collision union. */
    public static VoxelShape streetCollision(double[][] boxes, Direction facing) {
        return of(boxes, facing, 0, 0, 0, false, boxes.length >= 64);
    }

    private static VoxelShape of(double[][] boxes, Direction facing, double dx, double dy, double dz,
                                 boolean clip, boolean deferOptimization) {
        int n = rotY(facing) / 90;
        VoxelShape s = Shapes.empty();
        for (double[] b : boxes) {
            double x0 = b[0] - dx, y0 = b[1] - dy, z0 = b[2] - dz;
            double x1 = b[3] - dx, y1 = b[4] - dy, z1 = b[5] - dz;
            if (clip) {
                x0 = Math.max(0, x0); y0 = Math.max(0, y0); z0 = Math.max(0, z0);
                x1 = Math.min(16, x1); y1 = Math.min(16, y1); z1 = Math.min(16, z1);
            }
            if (x0 >= x1 || y0 >= y1 || z0 >= z1) continue;
            for (int i = 0; i < n; i++) {
                double t0 = x0, t1 = x1;
                x0 = 16 - z1;
                x1 = 16 - z0;
                z0 = t0;
                z1 = t1;
            }
            var next = Block.box(x0, y0, z0, x1, y1, z1);
            s = deferOptimization
                    ? Shapes.joinUnoptimized(s, next, net.minecraft.world.phys.shapes.BooleanOp.OR)
                    : Shapes.or(s, next);
        }
        return s.optimize();
    }

    private Shape() {
    }
}
