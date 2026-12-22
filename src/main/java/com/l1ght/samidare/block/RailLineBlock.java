package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RailLineBlock extends ConnBlock {
    private final double[] singlePost;

    public RailLineBlock(Properties p, double[]... boxes) {
        this(p, null, boxes);
    }

    public RailLineBlock(Properties p, double[] singlePost, double[][] boxes) {
        super(p, boxes);
        this.singlePost = singlePost;
        registerDefaultState(defaultBlockState().setValue(Props.OFFSET, Props.Offset.CENTER));
    }

    public static boolean hasSinglePost(String id) {
        return id.equals("guardrail_thrie_beam") || id.equals("guardrail_w_beam_white");
    }

    public static float shift(Props.Offset offset) {
        return switch (offset) {
            case LEFT -> -5.75f;
            case CENTER -> 0;
            case RIGHT -> 5.75f;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(Props.OFFSET);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = EdgePlacement.extend(context,
                defaultBlockState().setValue(FACING, EdgePlacement.front(context)),
                (neighbor, side) -> neighbor.is(this),
                neighbor -> defaultBlockState().setValue(FACING, neighbor.getValue(FACING))
                        .setValue(Props.OFFSET, neighbor.getValue(Props.OFFSET)));
        return connect(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState connect(BlockState s, BlockGetter l, BlockPos p) {
        Direction f = s.getValue(FACING);
        return s.setValue(conn(), Props.Conn.of(same(s, l, p, f.getClockWise()), same(s, l, p, f.getCounterClockWise())));
    }

    private boolean same(BlockState s, BlockGetter l, BlockPos p, Direction side) {
        BlockState n = l.getBlockState(p.relative(side));
        return n.is(this) && n.getValue(FACING) == s.getValue(FACING) && n.getValue(Props.OFFSET) == s.getValue(Props.OFFSET);
    }

    @Override
    protected VoxelShape computeShape(BlockState s) {
        float dz = shift(s.getValue(Props.OFFSET));
        double[][] b = singlePost != null && s.getValue(conn()) == Props.Conn.SINGLE
                ? new double[][]{singlePost} : boxes(s);
        double[][] moved = new double[b.length][];
        for (int i = 0; i < b.length; i++) moved[i] = Shape.b(b[i][0], b[i][1], b[i][2] + dz, b[i][3], b[i][4], b[i][5] + dz);
        return Shape.of(moved, s.getValue(FACING), 0, 0);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult hit) {
        if (!pl.isShiftKeyDown() || !pl.getMainHandItem().isEmpty() || !pl.mayBuild()) return InteractionResult.PASS;
        if (!l.isClientSide()) {
            l.setBlock(p, connect(s.setValue(Props.OFFSET, s.getValue(Props.OFFSET).next()), l, p), UPDATE_ALL);
            l.playSound(null, p, getSoundType(s, l, p, pl).getPlaceSound(), SoundSource.BLOCKS, 1, 1);
        }
        return (l.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
