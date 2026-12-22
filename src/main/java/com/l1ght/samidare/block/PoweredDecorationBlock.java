package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

public final class PoweredDecorationBlock extends FacingBlock {
    private final boolean wallMounted;

    public PoweredDecorationBlock(Properties properties, double[]... boxes) {
        this(properties, false, boxes);
    }

    public PoweredDecorationBlock(Properties properties, boolean wallMounted, double[]... boxes) {
        super(properties, boxes);
        this.wallMounted = wallMounted;
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, false));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!wallMounted) return super.getStateForPlacement(context);
        Direction wallFace = context.getClickedFace();
        return wallFace.getAxis().isHorizontal() ? defaultBlockState().setValue(FACING, wallFace) : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!wallMounted) return super.canSurvive(state, level, pos);
        Direction front = state.getValue(FACING);
        BlockPos back = pos.relative(front.getOpposite());
        if (!level.hasChunkAt(back)) return false;
        var support = level.getBlockState(back);
        if (support.getBlock() instanceof com.l1ght.samidare.home.HomeBlock panel && panel.id.equals("media_wall"))
            return support.getValue(FACING) == front;
        return support.isFaceSturdy(level, back, front, SupportType.CENTER);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return wallMounted && side == state.getValue(FACING).getOpposite() && level.hasChunkAt(neighborPos)
                && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, side, neighborPos, neighbor, random);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockStateProperties.LIT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            level.setBlock(pos, state.cycle(BlockStateProperties.LIT), UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, .35f, 1);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

}
