package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class MeshPostBlock extends FacingBlock {
    private final String id;

    public MeshPostBlock(Properties properties, String id, double[]... boxes) {
        super(properties, boxes);
        this.id = id;
    }

    boolean hasPort(BlockState state, Direction side) {
        Direction facing = state.getValue(FACING);
        Direction east = facing.getClockWise();
        return switch (id) {
            case "green_mesh_corner_post" -> side == east || side == facing.getOpposite();
            case "green_mesh_end_post" -> side == east;
            default -> side.getAxis() == east.getAxis();
        };
    }

    @Override
    protected void onPlace(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!level.isClientSide && !previous.is(this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
            net.minecraft.util.RandomSource random) {
        PanelChunkRefresh.refreshPlacement(level, pos);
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
            state = connect(state, side, context.getLevel().getBlockState(context.getClickedPos().relative(side)));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        return side.getAxis().isHorizontal() ? connect(state, side, neighbor) : state;
    }

    BlockState connect(BlockState state, Direction side, BlockState neighbor) {
        return state.setValue(GuardrailBlock.ARMS.get(side), hasPort(state, side) && (
                neighbor.getBlock() instanceof ConnectedPanelBlock panel && panel.greenMesh() && panel.hasPort(neighbor, side.getOpposite())
                || neighbor.getBlock() instanceof MeshPostBlock post && post.hasPort(neighbor, side.getOpposite())
                || neighbor.getBlock() instanceof ExportedMultiBlock.Gate gate
                   && gate.connectsMesh(neighbor, ConnectedPanelBlock.Mesh.GREEN, side.getOpposite())));
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        VoxelShape shape = super.computeShape(state);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (state.getValue(GuardrailBlock.ARMS.get(side))) {
                shape = Shapes.or(shape, Shape.of(new double[][]{Shape.b(7.4, 0, 0, 8.6, 16, 8)}, side, 0, 0));
            }
        }
        return shape.optimize();
    }
}
