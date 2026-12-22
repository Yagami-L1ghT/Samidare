package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

public final class LargeTelevisionBlock extends ExportedMultiBlock {
    private final boolean wallMounted;

    public LargeTelevisionBlock(Properties properties, boolean wallMounted) {
        super(properties, 3, 2,index -> outlines(index, wallMounted));
        this.wallMounted = wallMounted;
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, false));
    }

    @Override
    protected boolean needsSupport(int col) {
        return !wallMounted;
    }

    @Override
    public BlockPlaceContext placementContext(BlockPlaceContext context) {
        if (!wallMounted) return super.placementContext(context);
        Direction wallFace = context.getClickedFace();
        if (!wallFace.getAxis().isHorizontal()) return null;
        // ExportedMultiBlock grows clockwise from column zero. The clicked wall is behind column one.
        var anchor = context.getClickedPos().relative(wallFace.getCounterClockWise());
        var shifted = BlockPlaceContext.at(context, anchor, wallFace);
        return shifted.getClickedPos().equals(anchor) ? shifted : null;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!wallMounted) return super.getStateForPlacement(context);
        Direction wallFace = context.getClickedFace();
        return wallFace.getAxis().isHorizontal() ? defaultBlockState().setValue(FACING, wallFace) : null;
    }

    private BlockPos mount(BlockState state, BlockPos pos) {
        Direction front = state.getValue(FACING);
        // The mounting bracket is in the middle column, not behind the far ends of the screen.
        return anchorPos(state, pos).relative(front.getClockWise()).relative(front.getOpposite());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!wallMounted) return super.canSurvive(state, level, pos);
        BlockPos back = mount(state, pos);
        return level.hasChunkAt(back) && level.getBlockState(back).isFaceSturdy(level, back,
                state.getValue(FACING), SupportType.CENTER);
    }

    @Override
    public boolean hasSupport(Level level, BlockPos anchor, BlockState state) {
        return wallMounted ? canSurvive(state, level, anchor) : super.hasSupport(level, anchor, state);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        if (wallMounted && neighborPos.equals(mount(state, pos)) && level.hasChunkAt(neighborPos)
                && !canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, side, neighborPos, neighbor, random);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockStateProperties.LIT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            boolean lit = !state.getValue(BlockStateProperties.LIT);
            setAll(level, state, pos, part -> part.setValue(BlockStateProperties.LIT, lit));
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, .35f, 1);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    private static double[][] outlines(int index, boolean wallMounted) {
        int col = index % 3, row = index / 3;
        double left = col == 0 ? 1.8 : 0, right = col == 2 ? 14.2 : 16;
        double top = row == 1 ? (wallMounted ? 9 : 8.4) : 16;
        var panel = Shape.b(left, !wallMounted && row == 0 ? 2 : 0, wallMounted ? 12.8 : 6.4,
                right, top, wallMounted ? 16 : 8.7);
        if (wallMounted || row != 0) return new double[][]{panel};
        var stand = Shape.b(col == 0 ? 9 : 0, 0, 6.4, col == 2 ? 7 : 16, 2, 10.6);
        return new double[][]{panel, stand};
    }
}
