package com.l1ght.samidare.block;

import com.l1ght.samidare.block.konbini.FasciaBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class MountedFittingBlock extends FacingBlock {
    public enum Kind {
        BENCH(10, 0, 0), TIMETABLE(14.45, 0, 1), SIGN(4.15, -8.6, 2), GLAZING_TRIM(16, 0, -1);

        public final double depth, height;
        private final int row;

        Kind(double depth, double height, int row) {
            this.depth = depth;
            this.height = height;
            this.row = row;
        }

        public static Kind forId(String id) {
            return switch (id) {
                case "bus_shelter_bench" -> BENCH;
                case "bus_stop_timetable_arm" -> TIMETABLE;
                case "bus_stop_sign_shelter" -> SIGN;
                case "konbini_facade_trim" -> GLAZING_TRIM;
                default -> null;
            };
        }
    }

    public static final BooleanProperty MOUNTED = BooleanProperty.create("mounted");
    private final Kind kind;

    public MountedFittingBlock(Properties properties, Kind kind, double[]... boxes) {
        super(properties, boxes);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(MOUNTED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MOUNTED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        Direction face = context.getClickedFace();
        BlockPos pos = context.getClickedPos();
        if (face.getAxis().isHorizontal()) state = state.setValue(FACING, face);
        return connect(state, context.getLevel().getBlockState(pos.relative(state.getValue(FACING).getOpposite())));
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return side == state.getValue(FACING).getOpposite() ? connect(state, neighbor) : state;
    }

    private BlockState connect(BlockState state, BlockState neighbor) {
        boolean compatible = kind == Kind.GLAZING_TRIM
                ? neighbor.getBlock() instanceof FasciaBlock || neighbor.getBlock() instanceof WallFixtureBlock
                : neighbor.getBlock() instanceof BusShelterBlock && MultiBlock.rowOf(neighbor) == kind.row;
        return state.setValue(MOUNTED, compatible && neighbor.getValue(FACING) == state.getValue(FACING));
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        if (!state.getValue(MOUNTED)) return super.computeShape(state);
        var shifted = new double[boxes.length][];
        for (int i = 0; i < boxes.length; i++) {
            double[] b = boxes[i];
            shifted[i] = Shape.b(b[0], b[1] + kind.height, b[2] + kind.depth,
                    b[3], b[4] + kind.height, b[5] + kind.depth);
        }
        return Shape.unclipped(shifted, state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (kind != Kind.BENCH) return InteractionResult.PASS;
        double depth = .64 + (state.getValue(MOUNTED) ? kind.depth / 16 : 0);
        return FurnitureSeat.sit(level, pos, player, state.getValue(FACING), 7.25 / 16, depth);
    }
}
