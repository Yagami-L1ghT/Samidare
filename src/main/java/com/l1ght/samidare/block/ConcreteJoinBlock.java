package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;

import static com.l1ght.samidare.block.Shape.b;

public final class ConcreteJoinBlock extends ConnBlock {
    public static final BooleanProperty BEARING = BooleanProperty.create("bearing");
    private final boolean beam;

    public ConcreteJoinBlock(Properties properties, boolean beam, double[]... boxes) {
        super(properties, boxes);
        this.beam = beam;
        registerDefaultState(defaultBlockState().setValue(BEARING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BEARING);
    }

    public boolean beam() {
        return beam;
    }

    private static boolean column(BlockState state) {
        return state.getBlock() instanceof Column;
    }

    @Override
    protected BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        Direction face = state.getValue(FACING);
        boolean right = column(level.getBlockState(pos.relative(face.getClockWise())));
        boolean left = column(level.getBlockState(pos.relative(face.getCounterClockWise())));
        return state.setValue(Props.CONN4, Props.Conn.of(right, left))
                .setValue(BEARING, beam && column(level.getBlockState(pos.below())));
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return side == Direction.DOWN || side.getAxis().isHorizontal() ? connect(state, level, pos) : state;
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        var parts = new ArrayList<>(java.util.Arrays.asList(boxes));
        Props.Conn links = state.getValue(Props.CONN4);
        double bottom = beam ? 4.2 : 0;
        if (links == Props.Conn.LEFT || links == Props.Conn.MIDDLE) parts.add(b(-2.1, bottom, 4.45, .18, 15.68, 11.55));
        if (links == Props.Conn.RIGHT || links == Props.Conn.MIDDLE) parts.add(b(15.82, bottom, 4.45, 18.1, 15.68, 11.55));
        if (state.getValue(BEARING)) parts.add(b(3.65, 0, 4.5, 12.35, 4.27, 11.5));
        return Shape.unclipped(parts.toArray(double[][]::new), state.getValue(FACING));
    }

    public static final class Column extends FacingBlock {
        public Column(Properties properties, double[]... boxes) {
            super(properties, boxes);
        }
    }
}
