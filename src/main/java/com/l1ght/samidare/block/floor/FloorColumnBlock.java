package com.l1ght.samidare.block.floor;

import com.l1ght.samidare.block.Props;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FloorColumnBlock extends Block {
    private static final VoxelShape SHAFT = Block.box(2, 0, 2, 14, 16, 14);
    private static final VoxelShape TOP = Block.box(1, 14, 1, 15, 16, 15);
    private static final VoxelShape BOTTOM = Block.box(1, 0, 1, 15, 2, 15);
    private static final VoxelShape[] SHAPES = {
            Shapes.or(SHAFT, TOP, BOTTOM), Shapes.or(SHAFT, BOTTOM), Shapes.or(SHAFT, TOP), SHAFT};

    public FloorColumnBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(Props.UP, false).setValue(Props.DOWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(Props.UP, Props.DOWN);
    }

    private boolean same(BlockState s) {
        return s.is(this);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockPos p = c.getClickedPos();
        return defaultBlockState()
                .setValue(Props.UP, same(c.getLevel().getBlockState(p.above())))
                .setValue(Props.DOWN, same(c.getLevel().getBlockState(p.below())));
    }

    @Override
    protected BlockState updateShape(BlockState s, net.minecraft.world.level.LevelReader l,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos p, net.minecraft.core.Direction d,
            BlockPos np, BlockState n, net.minecraft.util.RandomSource random) {
        if (d == Direction.UP) return s.setValue(Props.UP, same(n));
        if (d == Direction.DOWN) return s.setValue(Props.DOWN, same(n));
        return s;
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPES[(s.getValue(Props.UP) ? 1 : 0) | (s.getValue(Props.DOWN) ? 2 : 0)];
    }
}
