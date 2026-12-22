package com.l1ght.samidare.block;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class AeroChairBlock extends FacingBlock {
    public static final Props.AeroColor DROP_DEFAULT = Props.AeroColor.LIME;
    public static final Props.AeroColor BUBBLE_DEFAULT = Props.AeroColor.BLUE;

    private static final double[] FOOT = Shape.b(3, 0, 3, 13, .95, 13);
    private static final double[] PEDESTAL = Shape.b(6, .95, 6, 10, 5.75, 10);
    private static final double[][] DROP_BODY = {FOOT, PEDESTAL,
            Shape.b(2, 5.75, 1.5, 14, 7.85, 9.5),
            Shape.b(2, 6, 9.5, 14, 12, 12.5),
            Shape.b(4, 12, 9.5, 12, 15.5, 12.5)};
    private static final double[][] BUBBLE_BODY = {FOOT, PEDESTAL,
            Shape.b(2, 5.75, 2.5, 14, 7.85, 10.5),
            Shape.b(3.5, 7.5, 10.5, 12.5, 16, 12.83)};
    private static final double[][] DROP_TIP = {Shape.b(7, 15.5, 9.5, 9, 17, 12.5)};
    private static final double[][] BUBBLE_HOOD = {
            Shape.b(1, 8, 3.25, 2, 15, 13.5),
            Shape.b(14, 8, 3.25, 15, 15, 13.5),
            Shape.b(3.5, 16.5, 3.25, 12.5, 18.5, 13.5),
            Shape.b(2.25, 7.5, 13.35, 13.75, 15.5, 13.5)};

    private final boolean bubble;
    private final UsableFurnitureBlock.Seat seat;
    private final Map<Direction, VoxelShape> collision = new EnumMap<>(Direction.class);
    private final Map<Direction, VoxelShape> outline = new EnumMap<>(Direction.class);

    public AeroChairBlock(Properties properties, boolean bubble) {
        super(properties);
        this.bubble = bubble;
        seat = new UsableFurnitureBlock.Seat(7.85 / 16, (bubble ? 6.5 : 5.5) / 16);
        double[][] body = bubble ? BUBBLE_BODY : DROP_BODY;
        double[][] trim = bubble ? BUBBLE_HOOD : DROP_TIP;
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shape.of(body, facing, 0, 0);
            collision.put(facing, shape);
            outline.put(facing, Shapes.or(shape, Shape.unclipped(trim, facing)).optimize());
        }
        registerDefaultState(defaultBlockState().setValue(Props.AERO_COLOR, defaultColor()));
    }

    public Props.AeroColor defaultColor() {
        return bubble ? BUBBLE_DEFAULT : DROP_DEFAULT;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(properties -> new AeroChairBlock(properties, bubble));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Props.AERO_COLOR);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return outline.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return collision.get(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return seat.use(state, level, pos, player);
        if (!level.isClientSide()) level.setBlock(pos, state.cycle(Props.AERO_COLOR), UPDATE_CLIENTS);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
