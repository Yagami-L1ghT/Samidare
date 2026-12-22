package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ShiftPanelBlock extends ConnectedPanelBlock {
    private final boolean noiseWall, noiseCap;

    public ShiftPanelBlock(Properties properties, String id, int height, double[]... postBoxes) {
        super(properties, height, false, false, postBoxes);
        noiseWall = id.equals("noise_wall_clear") || id.equals("noise_wall_metal");
        noiseCap = id.equals("noise_wall_top");
        registerDefaultState(defaultBlockState().setValue(GuardrailBlock.NX, 1).setValue(GuardrailBlock.NZ, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(GuardrailBlock.NX, GuardrailBlock.NZ);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (!noiseCap) return state;
        var pos = context.getClickedPos();
        var below = context.getLevel().getBlockState(pos.below());
        if (!(below.getBlock() instanceof ShiftPanelBlock wall) || !wall.noiseWall) return state;
        return connect(state.setValue(GuardrailBlock.NX, below.getValue(GuardrailBlock.NX))
                .setValue(GuardrailBlock.NZ, below.getValue(GuardrailBlock.NZ)), context.getLevel(), pos);
    }

    @Override
    protected boolean samePanel(BlockState neighbor) {
        return super.samePanel(neighbor) || noiseWall && neighbor.getBlock() instanceof ShiftPanelBlock wall && wall.noiseWall;
    }

    private static IntegerProperty cross(Direction direction) {
        return direction.getAxis() == Direction.Axis.Z ? GuardrailBlock.NX : GuardrailBlock.NZ;
    }

    @Override
    protected boolean aligned(BlockState state, BlockState neighbor, Direction direction) {
        var axis = cross(direction);
        return neighbor.getBlock() instanceof ShiftPanelBlock ? neighbor.getValue(axis).equals(state.getValue(axis))
                : state.getValue(axis) == 1;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        int x = state.getValue(GuardrailBlock.NX), z = state.getValue(GuardrailBlock.NZ);
        BlockState out = super.rotate(state, rotation);
        return switch (rotation) {
            case CLOCKWISE_90 -> out.setValue(GuardrailBlock.NX, 2 - z).setValue(GuardrailBlock.NZ, x);
            case COUNTERCLOCKWISE_90 -> out.setValue(GuardrailBlock.NX, z).setValue(GuardrailBlock.NZ, 2 - x);
            case CLOCKWISE_180 -> out.setValue(GuardrailBlock.NX, 2 - x).setValue(GuardrailBlock.NZ, 2 - z);
            case NONE -> out;
        };
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = super.mirror(state, mirror);
        return switch (mirror) {
            case LEFT_RIGHT -> out.setValue(GuardrailBlock.NZ, 2 - state.getValue(GuardrailBlock.NZ));
            case FRONT_BACK -> out.setValue(GuardrailBlock.NX, 2 - state.getValue(GuardrailBlock.NX));
            case NONE -> out;
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !player.mayBuild()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            boolean ns = state.getValue(GuardrailBlock.ARMS.get(Direction.NORTH)) || state.getValue(GuardrailBlock.ARMS.get(Direction.SOUTH));
            boolean ew = state.getValue(GuardrailBlock.ARMS.get(Direction.EAST)) || state.getValue(GuardrailBlock.ARMS.get(Direction.WEST));
            Direction left = player.getDirection().getCounterClockWise();
            Direction.Axis shift;
            if (!ns && !ew) shift = state.getValue(FACING).getAxis();
            else if (ns && ew) shift = left.getAxis();
            else shift = ns ? Direction.Axis.X : Direction.Axis.Z;
            Direction first = left.getAxis() == shift ? left : player.getDirection();
            IntegerProperty axis = shift == Direction.Axis.X ? GuardrailBlock.NX : GuardrailBlock.NZ;
            int step = first.getAxisDirection().getStep(), v = state.getValue(axis) - 1;
            int next = (v == 0 ? step : v == step ? -step : 0) + 1;
            for (BlockPos cell : cells(state, anchorPos(state, pos))) {
                BlockState member = level.getBlockState(cell);
                if (member.is(this)) level.setBlock(cell, connect(member.setValue(axis, next), level, cell), UPDATE_ALL);
            }
            level.playSound(null, pos, getSoundType(state, level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 1, 1);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        double cx = 8 + (state.getValue(GuardrailBlock.NX) - 1) * GuardrailBlock.STEP;
        double cz = 8 + (state.getValue(GuardrailBlock.NZ) - 1) * GuardrailBlock.STEP;
        boolean north = state.getValue(GuardrailBlock.ARMS.get(Direction.NORTH));
        boolean south = state.getValue(GuardrailBlock.ARMS.get(Direction.SOUTH));
        boolean east = state.getValue(GuardrailBlock.ARMS.get(Direction.EAST));
        boolean west = state.getValue(GuardrailBlock.ARMS.get(Direction.WEST));
        if (!north && !south && !east && !west) {
            return super.computeShape(state).move((cx - 8) / 16, 0, (cz - 8) / 16);
        }
        VoxelShape shape = state.getValue(GuardrailBlock.POST) ? Block.box(cx - 1.8, 0, cz - 1.8, cx + 1.8, 16, cz + 1.8) : Shapes.empty();
        if (north) shape = Shapes.or(shape, Block.box(cx - 0.6, 0, 0, cx + 0.6, 16, cz));
        if (south) shape = Shapes.or(shape, Block.box(cx - 0.6, 0, cz, cx + 0.6, 16, 16));
        if (west) shape = Shapes.or(shape, Block.box(0, 0, cz - 0.6, cx, 16, cz + 0.6));
        if (east) shape = Shapes.or(shape, Block.box(cx, 0, cz - 0.6, 16, 16, cz + 0.6));
        return shape.optimize();
    }
}
