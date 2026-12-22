package com.l1ght.samidare.client.terminal;

import com.l1ght.samidare.terminal.BuildExamples;
import java.util.List;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** An arrow and outline on an actual pickable part of the support, not across a frame's opening. */
record GuideFace(List<Segment> segments) {
    static final int INK = 0xff008392;
    static final int WORLD_INK = 0xff5ee9ff;

    record Segment(Vec3 a, Vec3 b) {}

    static VoxelShape shape(BlockGetter level, BuildExamples.Attachment attachment) {
        var support = attachment.support();
        return level.getBlockState(support).getShape(level, support);
    }

    static GuideFace on(BuildExamples.Attachment attachment, VoxelShape shape) {
        if (shape.isEmpty()) return null;
        var face = attachment.face();
        var axis = face.getAxis();
        var u = axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        var v = axis == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y;
        boolean positive = face.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        double edge = positive ? shape.max(axis) : shape.min(axis);
        ToDoubleFunction<AABB> area = box -> (box.max(u) - box.min(u)) * (box.max(v) - box.min(v));
        AABB part = null;
        for (var box : shape.toAabbs()) {
            if (Math.abs((positive ? box.max(axis) : box.min(axis)) - edge) > 1e-6) continue;
            if (part == null || area.applyAsDouble(box) > area.applyAsDouble(part)) part = box;
        }
        if (part == null) return null;
        var origin = Vec3.atLowerCornerOf(attachment.support());
        double lift = edge + face.getAxisDirection().getStep() * .014;
        double centerU = (part.min(u) + part.max(u)) * .5, centerV = (part.min(v) + part.max(v)) * .5;
        double width = Math.min(.23, (part.max(u) - part.min(u)) * .84) * .5;
        double height = Math.min(.23, (part.max(v) - part.min(v)) * .84) * .5;
        var a = point(origin, axis, lift, centerU - width, centerV - height);
        var b = point(origin, axis, lift, centerU + width, centerV - height);
        var c = point(origin, axis, lift, centerU + width, centerV + height);
        var d = point(origin, axis, lift, centerU - width, centerV + height);
        var tip = point(origin, axis, lift, centerU, centerV);
        var normal = Vec3.atLowerCornerOf(face.getUnitVec3i());
        var tail = tip.add(normal.scale(.47));
        var arrowHead = tip.add(normal.scale(.14));
        var wingU = point(Vec3.ZERO, axis, 0, .095, 0);
        var wingV = point(Vec3.ZERO, axis, 0, 0, .095);
        return new GuideFace(List.of(new Segment(a, b), new Segment(b, c), new Segment(c, d), new Segment(d, a),
                new Segment(tail, tip), new Segment(arrowHead.add(wingU), tip), new Segment(arrowHead.subtract(wingU), tip),
                new Segment(arrowHead.add(wingV), tip), new Segment(arrowHead.subtract(wingV), tip)));
    }

    private static Vec3 point(Vec3 origin, Direction.Axis axis, double n, double u, double v) {
        return switch (axis) {
            case X -> origin.add(n, v, u);
            case Y -> origin.add(u, n, v);
            case Z -> origin.add(u, v, n);
        };
    }
}
