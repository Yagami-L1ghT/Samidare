package com.l1ght.samidare.block;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Adds rotated pieces to a block's selection and picking shape. */
public final class OrientedOutline extends ArrayVoxelShape {
    private static final Vec3 CENTER = new Vec3(.5, .5, .5);
    public record Piece(AABB box, Direction.Axis axis, float angle, Vec3 pivot) {
        public Piece(double[] box, Direction.Axis axis, double degrees, double x, double y, double z) {
            this(new AABB(box[0] / 16, box[1] / 16, box[2] / 16, box[3] / 16, box[4] / 16, box[5] / 16),
                    axis, (float) Math.toRadians(degrees), new Vec3(x / 16, y / 16, z / 16));
        }

        Vec3 rotate(Vec3 vector, float rotation) {
            return switch (axis) {
                case X -> vector.xRot(rotation);
                case Y -> vector.yRot(rotation);
                case Z -> vector.zRot(rotation);
            };
        }

        Vec3 turn(Vec3 point, float rotation) {
            return rotate(point.subtract(pivot), rotation).add(pivot);
        }
    }

    private final VoxelShape base;
    private final List<Piece> pieces;
    private final float yaw;

    public OrientedOutline(VoxelShape base, List<Piece> pieces, Direction facing) {
        super(BitSetDiscreteVoxelShape.withFilledBounds(1, 1, 1, 0, 0, 0, 1, 1, 1),
                new double[]{0, 1}, new double[]{0, 1}, new double[]{0, 1});
        yaw = (float) Math.toRadians(-Shape.rotY(facing));
        this.base = base;
        this.pieces = List.copyOf(pieces);
    }

    private Vec3 world(Piece piece, Vec3 point) {
        return piece.turn(point, piece.angle()).subtract(CENTER).yRot(yaw).add(CENTER);
    }

    @Override
    public BlockHitResult clip(Vec3 start, Vec3 end, BlockPos pos) {
        Vec3 offset = Vec3.atLowerCornerOf(pos);
        Vec3 from = start.subtract(offset).subtract(CENTER).yRot(-yaw).add(CENTER);
        Vec3 to = end.subtract(offset).subtract(CENTER).yRot(-yaw).add(CENTER);
        BlockHitResult nearest = base.clip(start, end, pos);
        double distance = nearest == null ? Double.POSITIVE_INFINITY : nearest.getLocation().distanceToSqr(start);
        for (var piece : pieces) {
            var a = piece.turn(from, -piece.angle());
            var b = piece.turn(to, -piece.angle());
            var hit = AABB.clip(List.of(piece.box()), a, b, BlockPos.ZERO);
            if (hit == null) continue;
            var at = world(piece, hit.getLocation()).add(offset);
            double depth = at.distanceToSqr(start);
            if (depth >= distance) continue;
            var normal = piece.rotate(Vec3.atLowerCornerOf(hit.getDirection().getUnitVec3i()), piece.angle()).yRot(yaw);
            nearest = new BlockHitResult(at, Direction.getApproximateNearest(normal.x, normal.y, normal.z), pos, false);
            distance = depth;
        }
        return nearest;
    }

    @Override
    public void forAllEdges(Shapes.DoubleLineConsumer consumer) {
        base.forAllEdges(consumer);
        for (var piece : pieces) {
            Vec3[] corners = new Vec3[8];
            for (int i = 0; i < corners.length; i++) {
                var b = piece.box();
                corners[i] = world(piece, new Vec3((i & 1) == 0 ? b.minX : b.maxX,
                        (i & 2) == 0 ? b.minY : b.maxY, (i & 4) == 0 ? b.minZ : b.maxZ));
            }
            for (int i = 0; i < corners.length; i++) {
                for (int axis = 1; axis <= 4; axis <<= 1) {
                    if ((i & axis) != 0) continue;
                    var a = corners[i];
                    var b = corners[i | axis];
                    consumer.consume(a.x, a.y, a.z, b.x, b.y, b.z);
                }
            }
        }
    }
}
