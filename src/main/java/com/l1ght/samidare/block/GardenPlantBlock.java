package com.l1ght.samidare.block;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.registry.GardenPlants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class GardenPlantBlock extends Block {
    private static final ResourceKey<Block> PLANTER_SOIL = ResourceKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath(Samidare.MOD_ID, "garden_planting_soil"));
    private final VoxelShape outline;
    private final boolean rooted;

    public GardenPlantBlock(Properties properties, double inset, double height) {
        super(properties);
        outline = box(inset, 0, inset, 16 - inset, height, 16 - inset);
        rooted = inset == 1;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return rooted ? lower(outline, level, pos) : outline;
    }

    public static double plantOffset(BlockGetter level, BlockPos pos) {
        BlockState support = level.getBlockState(pos.below());
        if (support.getBlock() instanceof GardenPlanterBlock planter) return planter.plantOffset(support);
        return support.is(PLANTER_SOIL) ? 3.37 / 16 - 1 : 0;
    }

    private static VoxelShape lower(VoxelShape shape, BlockGetter level, BlockPos pos) {
        double offset = plantOffset(level, pos);
        return offset == 0 ? shape : shape.move(0, offset, 0);
    }

    public static final class Groundcover extends GardenPlantBlock {
        public static final BooleanProperty EAST = BlockStateProperties.EAST;
        public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;

        public Groundcover(Properties properties, double height) {
            super(properties, 1, height);
            registerDefaultState(defaultBlockState().setValue(EAST, false).setValue(SOUTH, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(EAST, SOUTH);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            var pos = context.getClickedPos();
            var level = context.getLevel();
            return defaultBlockState().setValue(EAST, isGroundcover(level.getBlockState(pos.east())))
                    .setValue(SOUTH, isGroundcover(level.getBlockState(pos.south())));
        }

        @Override
        protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction direction,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
            return switch (direction) {
                case EAST -> state.setValue(EAST, isGroundcover(neighbor));
                case SOUTH -> state.setValue(SOUTH, isGroundcover(neighbor));
                default -> state;
            };
        }

        private static boolean isGroundcover(BlockState state) {
            return state.getBlock() instanceof Groundcover;
        }
    }

    public static final class Hedge extends ConnBlock {
        public Hedge(Properties properties) {
            super(properties);
        }

        @Override
        protected Props.Conn compute(BlockGetter level, BlockPos pos, Direction facing) {
            return Props.Conn.of(linked(level, pos.relative(facing.getClockWise()), facing),
                    linked(level, pos.relative(facing.getCounterClockWise()), facing));
        }

        private boolean linked(BlockGetter level, BlockPos pos, Direction facing) {
            BlockState neighbor = level.getBlockState(pos);
            return neighbor.getBlock() instanceof Hedge && neighbor.getValue(FACING).getAxis() == facing.getAxis();
        }

        @Override
        protected VoxelShape computeShape(BlockState state) {
            var shape = state.getValue(Props.CONN4);
            double left = shape == Props.Conn.LEFT || shape == Props.Conn.MIDDLE ? 0 : 2;
            double right = shape == Props.Conn.RIGHT || shape == Props.Conn.MIDDLE ? 16 : 14;
            return Shape.unclipped(new double[][]{{left, 0, 3, right, 8, 13}}, state.getValue(FACING));
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return lower(super.getShape(state, level, pos, context), level, pos);
        }
    }

    public static final class WallVine extends FacingBlock {
        private static final int VARIATIONS = GardenPlants.GROWTH_WEIGHTS.size();
        private static final int TOTAL_WEIGHT = GardenPlants.GROWTH_WEIGHTS.stream().mapToInt(Integer::intValue).sum();
        public static final IntegerProperty GROWTH = IntegerProperty.create("growth", 0, VARIATIONS);

        public WallVine(Properties properties, boolean corner) {
            super(properties, corner ? new double[][]{{1, 0, 14.5, 15, 16, 16}, {14.5, 5, 6, 16, 15, 16}}
                    : new double[][]{{1, 0, 14.5, 15, 16, 16}});
            registerDefaultState(defaultBlockState().setValue(GROWTH, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(GROWTH);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
            if (!level.isClientSide()) {
                int current = state.getValue(GROWTH);
                if (current == 0) current = randomGrowth(state, pos);
                level.setBlock(pos, state.setValue(GROWTH, current % VARIATIONS + 1), UPDATE_CLIENTS);
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }

        private static int randomGrowth(BlockState state, BlockPos pos) {
            // Match WeightedBakedModel's selection so the first click visibly advances the model.
            int pick = Math.abs((int) RandomSource.create(state.getSeed(pos)).nextLong() % TOTAL_WEIGHT);
            for (int i = 0; i < VARIATIONS; i++) {
                pick -= GardenPlants.GROWTH_WEIGHTS.get(i);
                if (pick < 0) return i + 1;
            }
            return VARIATIONS;
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            BlockPos pos = context.getClickedPos();
            var level = context.getLevel();
            Direction face = context.getClickedFace();
            if (face.getAxis().isHorizontal()) {
                BlockState state = defaultBlockState().setValue(FACING, face);
                if (canSurvive(state, level, pos)) return state;
            }
            BlockState against = level.getBlockState(pos.relative(face.getOpposite()));
            if (against.getBlock() instanceof WallVine) {
                BlockState state = defaultBlockState().setValue(FACING, against.getValue(FACING));
                if (canSurvive(state, level, pos)) return state;
            }
            for (Direction looking : context.getNearestLookingDirections()) {
                if (!looking.getAxis().isHorizontal()) continue;
                BlockState state = defaultBlockState().setValue(FACING, looking.getOpposite());
                if (canSurvive(state, level, pos)) return state;
            }
            return null;
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            Direction face = state.getValue(FACING);
            BlockPos support = pos.relative(face.getOpposite());
            return level.getBlockState(support).isFaceSturdy(level, support, face, SupportType.CENTER);
        }

        @Override
        protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction direction,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
            if (direction == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos)) {
                return Blocks.AIR.defaultBlockState();
            }
            return state;
        }
    }
}
