package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;

public class MultiBlockItem extends BlockItem {
    private final MultiBlock multi;

    public MultiBlockItem(MultiBlock multi) {
        super(multi, new Properties());
        this.multi = multi;
    }

    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        return multi.placementContext(context);
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        Level level = context.getLevel();
        BlockPos anchor = context.getClickedPos();
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        var player = context.getPlayer();
        var collision = player == null ? CollisionContext.empty() : CollisionContext.of(player);
        List<BlockPos> positions = multi.cells(state, anchor);
        List<BlockState> members = new ArrayList<>(positions.size());
        for (int index = 0; index < positions.size(); index++) {
            BlockPos pos = positions.get(index);
            BlockState part = multi.memberAt(state, index);
            if (multi instanceof ConnectedPanelBlock panel) part = panel.connect(part, level, pos);
            if (multi instanceof MeshTransitionPostBlock post) part = post.connect(part, level, pos);
            if (multi instanceof com.l1ght.samidare.urban.StreetBlock street && street.connectsTallWindow()) {
                part = street.connect(part, level, pos);
            }
            if (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || player != null && (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand()))
                    || !level.getBlockState(pos).canBeReplaced(BlockPlaceContext.at(context, pos, context.getClickedFace()))
                    || !level.isUnobstructed(part, pos, collision)) return false;
            members.add(part);
        }
        if (!multi.hasSupport(level, anchor, state)) return false;
        List<BlockSnapshot> snapshots = new ArrayList<>(positions.size());
        for (int index = 0; index < positions.size(); index++) {
            BlockPos pos = positions.get(index);
            snapshots.add(BlockSnapshot.create(level.dimension(), level, pos));
            if (!level.setBlock(pos, members.get(index), Block.UPDATE_ALL)) {
                for (int restore = snapshots.size() - 2; restore >= 0; restore--) {
                    snapshots.get(restore).restore(Block.UPDATE_ALL);
                }
                return false;
            }
        }
        if (!level.isClientSide && !level.captureBlockSnapshots && level instanceof net.minecraft.server.level.ServerLevel server
                && (multi instanceof ConnectedPanelBlock || multi instanceof MeshTransitionPostBlock || multi instanceof ExportedMultiBlock.Gate
                    || multi instanceof com.l1ght.samidare.urban.StreetBlock street && street.connectsTallWindow())) {
            PanelChunkRefresh.refreshPlacement(server, positions);
        }
        return true;
    }
}
