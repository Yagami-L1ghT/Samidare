package com.l1ght.samidare.block;

import com.l1ght.samidare.placement.BuildItem;
import com.l1ght.samidare.placement.PlacementTurn;
import com.l1ght.samidare.tabletop.SurfaceActions;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;

public class MultiBlockItem extends BuildItem {
    private final MultiBlock multi;
    private final boolean structure;

    public MultiBlockItem(MultiBlock multi) {
        super(multi);
        this.multi = multi;
        // City fixtures and street modules can have w=h=1 but non-rectangular footprints.
        this.structure = multi instanceof com.l1ght.samidare.home.HomeBlock home ? home.multiple()
                : multi instanceof com.l1ght.samidare.urban.StreetBlock street
                ? street.hasStructure() : multi.cells(multi.defaultBlockState(), BlockPos.ZERO).size() > 1;
    }

    @Override public boolean supportsPreview() {
        return structure || super.supportsPreview();
    }

    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        var placement = multi.placementContext(context);
        // Vanilla at(...) creates a fresh context for a different anchor (e.g. hanging signs).
        // Preserve the virtual yaw there, but never erase a custom snapped context.
        return placement != null && placement != context && placement.getClass() == BlockPlaceContext.class
                ? PlacementTurn.orient(placement, context.getHorizontalDirection()) : placement;
    }

    @Override
    protected Plan cells(BlockPlaceContext context, BlockState state, boolean valid) {
        Level level = context.getLevel();
        BlockPos anchor = context.getClickedPos();
        var player = context.getPlayer();
        var collision = player == null ? CollisionContext.empty() : CollisionContext.of(player);
        List<BlockPos> positions = multi.cells(state, anchor);
        List<Cell> members = new ArrayList<>(positions.size());
        for (int index = 0; index < positions.size(); index++) {
            BlockPos pos = positions.get(index);
            BlockState part = multi.memberAt(state, index);
            if (!valid || level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
                valid = false;
                members.add(new Cell(pos, part));
                continue;
            }
            if (multi instanceof ConnectedPanelBlock panel) part = panel.connect(part, level, pos);
            if (multi instanceof MeshTransitionPostBlock post) part = post.connect(part, level, pos);
            if (multi instanceof com.l1ght.samidare.urban.StreetBlock street && street.connectsTallWindow()) {
                part = street.connect(part, level, pos);
            }
            if (player != null && (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand()))
                    || !level.getBlockState(pos).canBeReplaced(BlockPlaceContext.at(context, pos, context.getClickedFace()))
                    || !level.isUnobstructed(part, pos, collision) || SurfaceActions.overlaps(level, pos, part)) valid = false;
            members.add(new Cell(pos, part));
        }
        return new Plan(List.copyOf(members), Vec3.ZERO, valid && multi.hasSupport(level, anchor, state));
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        Level level = context.getLevel();
        Plan plan = cells(context, state, true);
        if (!plan.valid()) return false;
        List<BlockSnapshot> snapshots = new ArrayList<>(plan.cells().size());
        for (Cell cell : plan.cells()) {
            BlockPos pos = cell.pos();
            snapshots.add(BlockSnapshot.create(level.dimension(), level, pos));
            if (!level.setBlock(pos, cell.state(), Block.UPDATE_ALL)) {
                for (int restore = snapshots.size() - 2; restore >= 0; restore--) {
                    snapshots.get(restore).restore(Block.UPDATE_ALL);
                }
                return false;
            }
        }
        if (!level.isClientSide() && !level.captureBlockSnapshots && level instanceof net.minecraft.server.level.ServerLevel server
                && (multi instanceof ConnectedPanelBlock || multi instanceof MeshTransitionPostBlock || multi instanceof ExportedMultiBlock.Gate
                    || multi instanceof com.l1ght.samidare.urban.StreetBlock street && street.connectsTallWindow())) {
            PanelChunkRefresh.refreshPlacement(server, plan.cells().stream().map(Cell::pos).toList());
        }
        return true;
    }
}
