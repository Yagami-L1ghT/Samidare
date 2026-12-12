package com.l1ght.samidare.block;

import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import static com.l1ght.samidare.block.Shape.b;

public final class AcSupportBlock extends FacingBlock {
    public static final double PLINTH_HEIGHT = 6.4;
    private static final double[][] PLINTH = {
            b(1, 0, 2, 5, 5.6, 14), b(11, 0, 2, 15, 5.6, 14),
            b(.6, 5.6, 2.6, 15.4, PLINTH_HEIGHT, 3.6), b(.6, 5.6, 12.4, 15.4, PLINTH_HEIGHT, 13.4),
            b(1.48, 5.6, 3.6, 3.72, PLINTH_HEIGHT, 12.4), b(12.73, 5.6, 3.6, 14.97, PLINTH_HEIGHT, 12.4)
    };
    private static final double[][] BRACKET = {
            b(1.5, 3.8, 14.6, 3.7, 14.8, 16), b(12.75, 3.8, 14.6, 14.95, 14.8, 16),
            b(2.1, 13.4, 1, 3.1, 14.8, 14.6), b(13.35, 13.4, 1, 14.35, 14.8, 14.6),
            b(2.2, 5.1, 12, 3, 8.15, 14.7), b(13.45, 5.1, 12, 14.25, 8.15, 14.7),
            b(2.2, 7.76, 9.25, 3, 10.7, 12.35), b(13.45, 7.76, 9.25, 14.25, 10.7, 12.35),
            b(2.2, 10.3, 6.4, 3, 13.4, 9.65), b(13.45, 10.3, 6.4, 14.25, 13.4, 9.65),
            b(1.48, 14.8, 2.8, 14.97, 15.4, 4.4), b(1.48, 14.8, 10.8, 14.97, 15.4, 12.4),
            b(1.48, 15.4, 2.8, 3.72, 16, 4.4), b(1.48, 15.4, 10.8, 3.72, 16, 12.4),
            b(12.73, 15.4, 2.8, 14.97, 16, 4.4), b(12.73, 15.4, 10.8, 14.97, 16, 12.4)
    };
    private final boolean plinth;
    private final boolean flush;
    private final ConcurrentHashMap<BlockState, VoxelShape> installedOutline = new ConcurrentHashMap<>();

    public AcSupportBlock(Properties properties, boolean plinth) {
        this(properties, plinth, false);
    }

    public AcSupportBlock(Properties properties, boolean plinth, boolean flush) {
        super(properties, flush ? new double[][]{b(0, 12, 0, 16, 16, 16)} : plinth ? PLINTH : BRACKET);
        this.plinth = plinth;
        this.flush = flush;
    }

    public boolean isPlinth() {
        return plinth && !flush;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        BlockState above = context.getLevel().getBlockState(context.getClickedPos().above());
        if (above.getBlock() instanceof FanBlock.Outdoor) return state.setValue(FACING, above.getValue(FACING));
        Direction face = context.getClickedFace();
        return !plinth && face.getAxis().isHorizontal() ? state.setValue(FACING, face) : state;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape base = super.getShape(state, level, pos, context);
        if (!isPlinth()) return base;
        BlockPos upper = pos.above();
        BlockState above = level.getBlockState(upper);
        if (!FanBlock.Outdoor.onPlinth(above) || state.getValue(FACING) != above.getValue(FACING)) return base;
        // A ray through this cell must also be able to hit the lower part of the mounted unit.
        return installedOutline.computeIfAbsent(state, key -> {
            VoxelShape lowUnit = above.getShape(level, upper, context).move(0, 1, 0);
            return Shapes.or(base, Shapes.joinUnoptimized(lowUnit, Shapes.block(), BooleanOp.AND));
        });
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return super.getShape(state, level, pos, context);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!isPlinth() || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        BlockPos upper = pos.above();
        BlockState above = level.getBlockState(upper);
        return FanBlock.Outdoor.onPlinth(above) ? above.use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit.withPosition(upper)) : InteractionResult.PASS;
    }
}
