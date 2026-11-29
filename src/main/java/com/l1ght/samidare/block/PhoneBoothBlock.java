package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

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
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // The handset and glass walls are fixed. Operate the front leaf from either side.
        if (hit.getDirection().getAxis() != state.getValue(FACING).getAxis() && !state.getValue(OPEN)) {
            return InteractionResult.PASS;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }
}
