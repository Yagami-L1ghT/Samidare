package com.l1ght.samidare.block;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import static com.l1ght.samidare.block.Shape.b;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;

public final class PhoneBoothBlock extends ExportedMultiBlock.Gate {
    // Keep the hinge at the same pivot as the Blockbench door leaves.
    private static final double PIVOT_X = 1.62;
    private static final double PIVOT_Z = 1.20;
    private static final double[] CLOSED_LEAF = b(1.52, 1.15, .82, 14.48, 30.12, 1.48);
    private static final double[] OPEN_LEAF = outward(CLOSED_LEAF);
    private static final double[][] SHELL = {
            b(.45, 0, .45, 15.55, .75, 15.55),
            b(1.42, .75, .55, 14.58, 1.15, 2),
            b(.52, .75, .52, 1.52, 30.78, 15.48),
            b(14.48, .75, .52, 15.48, 30.78, 15.48),
            b(1.52, .75, 14.48, 14.48, 30.78, 15.48),
            b(1.52, 30.16, .52, 14.48, 30.78, 1.65),
            b(0, 30.78, 0, 16, 31.96, 16),
            b(2.78, 13.39, 10.14, 13.22, 14.03, 14.68),
            b(4, 14.03, 10.15, 12, 24.05, 14.54)
    };
    private final Map<BlockState, VoxelShape> collision = new ConcurrentHashMap<>();

    public PhoneBoothBlock(Properties properties) {
        super(properties, 1, 2, true, false);
    }

    private static double[] outward(double[] box) {
        return b(PIVOT_X + box[2] - PIVOT_Z, box[1], PIVOT_Z + PIVOT_X - box[3],
                PIVOT_X + box[5] - PIVOT_Z, box[4], PIVOT_Z + PIVOT_X - box[0]);
    }

    @Override
    protected double[][] boxes(BlockState state) {
        var parts = java.util.Arrays.copyOf(SHELL, SHELL.length + 1);
        parts[SHELL.length] = state.getValue(OPEN) ? OPEN_LEAF : CLOSED_LEAF;
        return Shape.inRow(parts, rowOf(state));
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        // Send a normal click on the in-cell hinge edge. Otherwise the client
        // ray can report a point on the swung leaf too far outside its owning
        // cell for the server to accept. The real collision still swings out.
        return Shape.of(boxes(state), state.getValue(FACING), 0, 0);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return collision.computeIfAbsent(state, s -> Shape.unclipped(boxes(s), s.getValue(FACING)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // Use the actual leaf, not a cardinal side of the enclosing cell. An open
        // leaf is perpendicular to the front and extends beyond that cell.
        var front = state.getValue(FACING);
        var right = front.getClockWise();
        var point = hit.getLocation().subtract(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
        double x = 8 + 16 * (point.x * right.getStepX() + point.z * right.getStepZ());
        double y = 16 * point.y + 16 * rowOf(state);
        double z = 8 - 16 * (point.x * front.getStepX() + point.z * front.getStepZ());
        double[] leaf = state.getValue(OPEN) ? OPEN_LEAF : CLOSED_LEAF;
        // The handle and window frame may be a few pixels in front of the panel's plane.
        if (x < leaf[0] - .7 || x > leaf[3] + .7 || y < leaf[1] - .4 || y > leaf[4] + .4
                || z < leaf[2] - .7 || z > leaf[5] + .7) return InteractionResult.PASS;
        return super.useWithoutItem(state, level, pos, player, hit);
    }
}
