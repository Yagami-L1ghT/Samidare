package com.l1ght.samidare.block;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ConcreteJoinBlock extends FacingBlock {
    public ConcreteJoinBlock(Properties properties, double[]... boxes) {
        super(properties, boxes);
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return GuardrailBlock.rotateArms(super.rotate(state, rotation), GuardrailBlock.ARMS, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return GuardrailBlock.mirrorArms(super.mirror(state, mirror), GuardrailBlock.ARMS, mirror);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        GuardrailBlock.ARMS.values().forEach(builder::add);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            state = link(state, side, context.getLevel().getBlockState(context.getClickedPos().relative(side)));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        return side.getAxis().isHorizontal() ? link(state, side, neighbor) : state;
    }

    private BlockState link(BlockState state, Direction side, BlockState neighbor) {
        return state.setValue(GuardrailBlock.ARMS.get(side), neighbor.getBlock() instanceof ConcreteJoinBlock);
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        VoxelShape result = super.computeShape(state);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!state.getValue(GuardrailBlock.ARMS.get(side)) || !column()
                    && side.getAxis() != state.getValue(FACING).getAxis()) continue;
            result = net.minecraft.world.phys.shapes.Shapes.or(result,
                    Shape.of(new double[][]{Shape.b(5, boxes[0][1], 0, 11, boxes[0][4], 8)}, side, 0, 0));
        }
        return result.optimize();
    }

    private boolean column() {
        return boxes[0][0] > 0;
    }
}
