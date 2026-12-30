package com.l1ght.samidare.block;

import com.l1ght.samidare.tabletop.Tabletop;
import com.l1ght.samidare.tabletop.SurfaceStore;
import com.l1ght.samidare.tabletop.SurfaceDevices;
import com.l1ght.samidare.tabletop.SurfaceGeometry;
import com.l1ght.samidare.tabletop.SurfaceActions;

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

    /** The coping extrudes the same closed cross section along local X. Only its
     * seven full-width parts have end caps tagged by SraShell. Never hide a corner. */
    public static final class Coping extends FacingBlock {
        public Coping(Properties properties, double[]... boxes) { super(properties, boxes); }

        @Override
        protected boolean skipRendering(BlockState state, BlockState neighbor, Direction side) {
            return (state == neighbor && side.getAxis().isHorizontal()
                    && side.getAxis() != state.getValue(FACING).getAxis()) || super.skipRendering(state, neighbor, side);
        }
    }

    /** Only reviewed full-length parts have cullface, in their model's local axis.
     * The asymmetric ballast lip rules out joins against a reversed track. */
    public static final class Extrusion extends FacingBlock {
        private final boolean vertical;

        public Extrusion(Properties properties, boolean vertical, double[]... boxes) {
            super(properties, boxes);
            this.vertical = vertical;
        }

        @Override
        protected boolean skipRendering(BlockState state, BlockState neighbor, Direction side) {
            if (state == neighbor && side.getAxis() == (vertical ? Direction.Axis.Y : state.getValue(FACING).getAxis()))
                return true;
            return super.skipRendering(state, neighbor, side);
        }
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
        VoxelShape shape = cache.computeIfAbsent(shapeKey(s), state -> {
            var result = computeShape(state);
            return hasDynamicShape() ? SurfaceGeometry.worktop(state, result) : result;
        });
        if (l == net.minecraft.world.level.EmptyBlockGetter.INSTANCE || !hasDynamicShape()) return shape;
        if (SurfaceStore.small(s)) {
            var tray = SurfaceStore.read(l,p,s);
            if (tray != null && !tray.geometry(s).parts().isEmpty()) return tray.geometry(s).parts().getFirst().outline();
        }
        return SurfaceDevices.move(s,l,p,shape);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape base = super.getCollisionShape(state,level,pos,context);
        return level != net.minecraft.world.level.EmptyBlockGetter.INSTANCE && hasDynamicShape() && (Tabletop.isTable(state) || SurfaceStore.small(state))
                ? SurfaceStore.collision(state,level,pos,base) : base;
    }

    @Override
    public BlockState playerWillDestroy(net.minecraft.world.level.Level level, BlockPos pos, BlockState state,
                                         net.minecraft.world.entity.player.Player player) {
        if (hasDynamicShape()) SurfaceActions.creativeBreak(player,pos,state);
        return super.playerWillDestroy(level,pos,state,player);
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return state.canOcclude() ? super.getShadeBrightness(state, level, pos) : 1;
    }
}
