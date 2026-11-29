package com.l1ght.samidare.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

public final class MeshTerminalBlock extends ConnectedPanelBlock {
    private enum Form { END, CORNER, TEE, GATE }

    private final Form form;

    public MeshTerminalBlock(Properties properties, String id, int height) {
        super(properties, height, false, false, false, Mesh.of(id));
        form = id.endsWith("_end_post") ? Form.END : id.endsWith("_corner_post") ? Form.CORNER
                : id.endsWith("_tee_post") ? Form.TEE : Form.GATE;
    }

    public static boolean handles(String id) {
        return (id.startsWith("green_mesh_tall_") || id.startsWith("ball_net_")) && id.endsWith("_post")
                || id.equals("green_mesh_tee_post") || id.equals("green_mesh_gate_post");
    }

    @Override
    protected boolean fixedPost() {
        return true;
    }

    @Override
    boolean hasPort(BlockState state, Direction side) {
        Direction front = state.getValue(FACING);
        Direction right = front.getClockWise();
        return switch (form) {
            case END -> side == right;
            case CORNER -> side == right || side == front.getOpposite();
            case TEE -> side == front || side.getAxis() == right.getAxis();
            case GATE -> side.getAxis() == right.getAxis();
        };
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
            for (var entry : GuardrailBlock.ARMS.entrySet()) {
                if (candidate.getValue(entry.getValue())) score += entry.getKey() == context.getClickedFace().getOpposite() ? 4 : 1;
            }
            if (score > bestScore) {
                best = candidate;
                bestScore = score;
            }
        }
        return best;
    }
}
