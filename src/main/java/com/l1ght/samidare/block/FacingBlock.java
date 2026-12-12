package com.l1ght.samidare.block;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FacingBlock extends HorizontalDirectionalBlock {
    protected final double[][] boxes;
    private final Map<BlockState, VoxelShape> cache = new ConcurrentHashMap<>();

    public FacingBlock(Properties p, double[]... boxes) {
        super(p);
        this.boxes = boxes;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(p -> new FacingBlock(p, boxes));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING, EdgePlacement.front(c));
    }

    protected double[][] boxes(BlockState s) {
        return boxes;
    }

    protected VoxelShape computeShape(BlockState s) {
        return Shape.of(boxes(s), s.getValue(FACING), 0, 0);
    }

    /** Canonical state with identical geometry. Never use it for placement, rendering, or saving. */
    protected BlockState shapeKey(BlockState state) { return state; }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return cache.computeIfAbsent(shapeKey(s), this::computeShape);
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return state.canOcclude() ? super.getShadeBrightness(state, level, pos) : 1;
    }
}
