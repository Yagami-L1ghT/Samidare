package com.l1ght.samidare.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

public final class MeshTerminalBlock extends ConnectedPanelBlock {
    public MeshTerminalBlock(Properties properties, String id, int height) {
        super(properties, height, false, false, false, Mesh.of(id), java.util.Objects.requireNonNull(MeshPostLayout.forId(id)));
    }

    public static boolean handles(String id) {
        return (id.startsWith("green_mesh_tall_") || id.startsWith("ball_net_")) && id.endsWith("_post")
                || id.equals("green_mesh_tee_post") || id.equals("green_mesh_gate_post");
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState preferred = super.getStateForPlacement(context);
        BlockState best = preferred;
        int bestScore = -1;
        Direction facing = preferred.getValue(FACING);
        for (int turn = 0; turn < 4; turn++, facing = facing.getClockWise()) {
            var candidate = connect(preferred.setValue(FACING, facing), context.getLevel(), context.getClickedPos());
            int score = 0;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (hasLink(candidate, side)) score += side == context.getClickedFace().getOpposite() ? 4 : 1;
            }
            if (score > bestScore) {
                best = candidate;
                bestScore = score;
            }
        }
        return best;
    }
}
