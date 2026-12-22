package com.l1ght.samidare.block.konbini;

import com.l1ght.samidare.block.Conn;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.block.Shape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public class CoolerBlock extends MultiBlock {
    private final boolean cabinet;
    public boolean cabinet() {
        return cabinet;
    }

    public CoolerBlock(Properties p) {
        this(p, new double[][]{Shape.b(0, 0, 0, 16, 32, 16)}, false);
    }

    public CoolerBlock(Properties p, double[][] boxes) {
        this(p, boxes, true);
    }

    private CoolerBlock(Properties p, double[][] boxes, boolean cabinet) {
        super(p, 1, 2, boxes);
        this.cabinet = cabinet;
        registerDefaultState(defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(Props.CONN4, net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN);
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, net.minecraft.world.level.Level level,
            BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (cabinet) return net.minecraft.world.InteractionResult.PASS;
        var open = net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;
        if (!level.isClientSide()) setAll(level, state, pos, member -> member.setValue(open, !state.getValue(open)));
        return (level.isClientSide() ? net.minecraft.world.InteractionResult.SUCCESS : net.minecraft.world.InteractionResult.CONSUME);
    }

    private BlockState connect(BlockState s, BlockGetter l, BlockPos p) {
        return s.setValue(Props.CONN4, Conn.line(l, p, this, s.getValue(FACING)));
    }

    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape computeShape(BlockState state) {
        if (cabinet) return super.computeShape(state);
        boolean open = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN);
        double[][] shape = {Shape.b(0, 0, .50, 16, 32, 16),
                open ? Shape.b(.73, 2.48, -14.3, 1.56, 29.02, .32)
                        : Shape.b(.72, 2.48, .08, 15.55, 29.02, .50)};
        return Shape.unclipped(Shape.inRow(shape, rowOf(state)), state.getValue(FACING));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockState s = super.getStateForPlacement(c);
        return s == null ? null : connect(s, c.getLevel(), c.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState s, net.minecraft.world.level.LevelReader l,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos p, net.minecraft.core.Direction d,
            BlockPos np, BlockState n, net.minecraft.util.RandomSource random) {
        BlockState r = super.updateShape(s, l, ticks, p, d, np, n, random);
        return r.is(this) && d.getAxis().isHorizontal() ? connect(r, l, p) : r;
    }
}
