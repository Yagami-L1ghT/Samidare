package com.l1ght.samidare.board;

import com.l1ght.samidare.block.ExportedMultiBlock;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.block.Props;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

public final class StationSignBlock extends ExportedMultiBlock implements EntityBlock {
    private final boolean hanging;

    public StationSignBlock(Properties properties, boolean hanging) {
        super(properties, 2, 2, index -> {
            double x = index % 2 == 0 ? 3.25 : 12.75;
            boolean upper = index >= 2;
            var panel = Shape.b(0, upper ? 0 : 13.7, 6.5, 16, upper ? 11.7 : 16, 9.5);
            if (hanging) {
                return upper ? new double[][]{panel, Shape.b(x - .8, 11.7, 7.2, x + .8, 15.6, 8.8),
                        Shape.b(x - 1.8, 15.6, 6.2, x + 1.8, 16, 9.8)}
                        : new double[][]{panel};
            }
            return new double[][]{Shape.b(x - 1.8, 0, 8.1, x + 1.8, upper ? 12.5 : 16, 11.7),
                    panel};
        });
        this.hanging = hanging;
        registerDefaultState(defaultBlockState().setValue(ClassroomBoardBlock.EDITED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ClassroomBoardBlock.EDITED);
    }

    @Override
    public BlockPlaceContext placementContext(BlockPlaceContext context) {
        if (!hanging) return context;
        if (context.getClickedFace() != Direction.DOWN) return null;
        BlockPos anchor = context.getClickedPos().below();
        var adjusted = BlockPlaceContext.at(context, anchor, Direction.DOWN);
        return adjusted.getClickedPos().equals(anchor) && adjusted.canPlace() ? adjusted : null;
    }

    @Override
    public boolean hasSupport(Level level, BlockPos anchor, Direction facing) {
        if (!hanging) return super.hasSupport(level, anchor, facing);
        for (BlockPos top : cells(facing, anchor).subList(w, w * h)) {
            BlockPos support = top.above();
            if (!level.getBlockState(support).isFaceSturdy(level, support, Direction.DOWN, SupportType.CENTER)) return false;
        }
        return true;
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction direction,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        if (!hanging) return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
        if (direction == Direction.UP && com.l1ght.samidare.block.MultiBlock.rowOf(state) == h - 1
                && !neighbor.isFaceSturdy(level, neighborPos, Direction.DOWN, SupportType.CENTER)) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (!anchor(state)) return null;
        var board = new BoardBlockEntity(pos, state);
        board.w = 2;
        board.h = 2;
        return board;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
            net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BoardBlockEntity board) board.update();
    }

    @Override
    protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
            net.minecraft.util.RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof BoardBlockEntity board) || !isComplete(level, state, pos)) return;
        boolean edited = !board.text.isBlank();
        setAll(level, state, pos, part -> part.setValue(ClassroomBoardBlock.EDITED, edited));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server) {
            if (!server.mayBuild() || !level.mayInteract(server, pos)) return InteractionResult.FAIL;
            BlockPos anchor = anchorPos(state, pos);
            if (!isComplete(level, state, anchor) || !level.mayInteract(server, anchor)) return InteractionResult.FAIL;
            if (level.getBlockEntity(anchor) == null) {
                level.setBlockEntity(newBlockEntity(anchor, level.getBlockState(anchor)));
            }
            BoardPackets.open(server, pos);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
