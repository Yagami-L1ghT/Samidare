package com.l1ght.samidare.block;

import com.mojang.serialization.MapCodec;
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
    private static final ThreadLocal<MeshPostLayout> CONSTRUCTING = new ThreadLocal<>();
    private final MeshPostLayout sockets;

    public MeshPostBlock(Properties properties, String id, double[]... boxes) {
        this(properties, java.util.Objects.requireNonNull(MeshPostLayout.forId(id)), boxes);
    }

    private MeshPostBlock(Properties properties, MeshPostLayout sockets, double[]... boxes) {
        super(layout(properties, sockets), boxes);
        CONSTRUCTING.remove();
        this.sockets = sockets;
        var state = defaultBlockState();
        for (var port : sockets.ports()) state = state.setValue(port.property(), false);
        registerDefaultState(state);
    }

    private static Properties layout(Properties properties, MeshPostLayout sockets) {
        CONSTRUCTING.set(sockets);
        return properties;
    }

    boolean hasPort(BlockState state, Direction side) {
        return sockets.hasPort(state, side);
    }

    @Override
    protected MapCodec<MeshPostBlock> codec() { return simpleCodec(p -> new MeshPostBlock(p, sockets, boxes)); }

    @Override
    protected void onPlace(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!level.isClientSide() && !previous.is(this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
            net.minecraft.util.RandomSource random) {
        PanelChunkRefresh.refreshPlacement(level, pos);
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return sockets.mirror(state, mirror);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CONSTRUCTING.get().properties());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState preferred = super.getStateForPlacement(context);
        BlockState result = preferred;
        int score = -1;
        var front = preferred.getValue(FACING);
        for (int turn = 0; turn < 4; turn++, front = front.getClockWise()) {
            BlockState state = preferred.setValue(FACING, front);
            int fits = 0;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (!hasPort(state, side)) continue;
                state = connect(state, side, context.getLevel().getBlockState(context.getClickedPos().relative(side)));
                if (sockets.connected(state, side)) {
                    fits += side == context.getClickedFace().getOpposite() ? 4 : 1;
                }
            }
            if (fits > score) {
                result = state;
                score = fits;
            }
        }
        return result;
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return side.getAxis().isHorizontal() ? connect(state, side, neighbor) : state;
    }

    BlockState connect(BlockState state, Direction side, BlockState neighbor) {
        return sockets.set(state, side,
                neighbor.getBlock() instanceof ConnectedPanelBlock panel && panel.greenMesh() && panel.hasPort(neighbor, side.getOpposite())
                || neighbor.getBlock() instanceof MeshPostBlock post && post.hasPort(neighbor, side.getOpposite())
                || neighbor.getBlock() instanceof MeshTransitionPostBlock post
                   && post.accepts(neighbor, ConnectedPanelBlock.Mesh.GREEN, side.getOpposite())
                || neighbor.getBlock() instanceof ExportedMultiBlock.Gate gate
                   && gate.connectsMesh(neighbor, ConnectedPanelBlock.Mesh.GREEN, side.getOpposite()));
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        VoxelShape shape = super.computeShape(state);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (sockets.connected(state, side)) {
                shape = Shapes.or(shape, Shape.of(new double[][]{Shape.b(7.4, 0, 0, 8.6, 16, 8)}, side, 0, 0));
            }
        }
        return shape.optimize();
    }
}
