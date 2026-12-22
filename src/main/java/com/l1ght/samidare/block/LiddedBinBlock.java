package com.l1ght.samidare.block;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

public class LiddedBinBlock extends MultiBlock {
    public enum Lid implements StringRepresentable {
        CLOSED("closed", ""), OPEN_EMPTY("open_empty", "_open"), OPEN_FILLED("open_filled", "_open_filled");

        private final String name;
        private final String modelSuffix;

        Lid(String name, String modelSuffix) {
            this.name = name;
            this.modelSuffix = modelSuffix;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public String modelSuffix() {
            return modelSuffix;
        }

        private Lid next() {
            return switch (this) {
                case CLOSED -> OPEN_EMPTY;
                case OPEN_EMPTY -> OPEN_FILLED;
                case OPEN_FILLED -> CLOSED;
            };
        }
    }

    public static final EnumProperty<Lid> LID = EnumProperty.create("lid", Lid.class);
    private final double[][] openBoxes;

    private LiddedBinBlock(Properties properties, int width, int height, double[][] closedBoxes, double[][] openBoxes) {
        super(properties, width, height, closedBoxes);
        this.openBoxes = openBoxes;
        registerDefaultState(defaultBlockState().setValue(LID, Lid.CLOSED));
    }

    public static LiddedBinBlock dumpster(Properties properties) {
        double[][] body = {
                Shape.b(-14.98, 2.3, 1.63, 14.98, 15.88, 14.16),
                Shape.b(-15.02, 15.88, 1.19, 15.02, 16.54, 14.62),
                Shape.b(-13.32, 0, 2.88, -11.58, 2.3, 4.76),
                Shape.b(11.58, 0, 2.88, 13.32, 2.3, 4.76),
                Shape.b(-13.32, 0, 10.69, -11.58, 2.3, 12.57),
                Shape.b(11.58, 0, 10.69, 13.32, 2.3, 12.57)
        };
        return new LiddedBinBlock(properties, 2, 2,
                withLid(body, Shape.b(-15.26, 16.54, 1.02, 15.26, 18.02, 14.62)),
                withLid(body, Shape.b(-15.26, 16.54, 8.42, 15.26, 22.2, 15.19),
                        Shape.b(-15.26, 22.2, 4.56, 15.26, 26.96, 10.1)));
    }

    public static LiddedBinBlock galvanized(Properties properties) {
        double[][] body = {
                Shape.b(3.10, 0, 1.85, 12.90, 5.85, 11.65),
                Shape.b(2.54, 5.85, 1.29, 13.46, 11.31, 12.21),
                Shape.b(2.07, 11.31, 0.82, 13.93, 11.86, 12.68)
        };
        return new Single(properties,
                withLid(body, Shape.b(1.99, 11.62, .74, 14.01, 12.39, 12.76),
                        Shape.b(7.04, 12.39, 6.53, 8.96, 13.30, 6.97)),
                withLid(body, Shape.b(1.99, 0, 12.65, 14.01, 11.92, 14.80),
                        Shape.b(7.04, 5.42, 14.44, 8.96, 6.52, 15.41)));
    }

    public static LiddedBinBlock cupRecycler(Properties properties) {
        double[][] body = {Shape.b(-15.64, 0, 8.62, 15.64, 14.34, 15.58)};
        return new LiddedBinBlock(properties, 2, 1, body, withLid(body,
                Shape.b(-14.19, 1.43, 4.50, -9.71, 11.28, 8.84),
                Shape.b(-10.21, 1.43, .02, -5.18, 11.28, 4.92),
                Shape.b(9.71, 1.43, 4.50, 14.19, 11.28, 8.84),
                Shape.b(5.18, 1.43, .02, 10.21, 11.28, 4.92)));
    }

    public static LiddedBinBlock clinic(Properties properties) {
        double[][] body = {
                Shape.b(4.2, 0, 4.05, 11.8, 8.23, 11.64),
                Shape.b(6.76, .28, 2.78, 9.24, .77, 4.91)
        };
        return new Single(properties, withLid(body, Shape.b(4.18, 8.23, 4.03, 11.82, 8.61, 11.90)),
                withLid(body, Shape.b(4.18, 8.13, 11.57, 11.82, 15.77, 11.95)));
    }

    public static LiddedBinBlock wheelie(Properties properties) {
        double[][] body = {
                Shape.b(3.25, 1.42, 4.43, 12.75, 9.86, 11.58),
                Shape.b(3.96, 0, 5.02, 12.04, 1.42, 5.79),
                Shape.b(2.62, 0, 9.58, 13.38, 2.26, 11.84),
                Shape.b(2.85, 9.58, 11.33, 13.15, 10.07, 12.98)
        };
        return new Single(properties,
                withLid(body, Shape.b(2.99, 9.86, 3.88, 13.01, 10.75, 11.77)),
                withLid(body, Shape.b(2.99, 9.86, 8.25, 13.01, 12.95, 11.77),
                        Shape.b(3.03, 12.95, 6.1, 12.97, 15.76, 8.68)));
    }

    public static LiddedBinBlock restroom(Properties properties) {
        return new WallMounted(properties, Shape.b(2.12, 2.94, 11.13, 13.88, 13.92, 16));
    }

    private static double[][] withLid(double[][] body, double[]... lid) {
        double[][] boxes = Arrays.copyOf(body, body.length + lid.length);
        System.arraycopy(lid, 0, boxes, body.length, lid.length);
        return boxes;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LID);
    }

    @Override
    protected double[][] boxes(BlockState state) {
        return state.getValue(LID) == Lid.CLOSED ? super.boxes(state) : openBoxes;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            Lid next = state.getValue(LID).next();
            if (!isComplete(level, state, anchorPos(state, pos))) return InteractionResult.PASS;
            setAll(level, state, pos, member -> member.setValue(LID, next));
            if (next != Lid.OPEN_FILLED) {
                level.playSound(null, pos, next == Lid.CLOSED ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.IRON_TRAPDOOR_OPEN,
                        SoundSource.BLOCKS, .38f, 1.1f);
            }
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    private static class Single extends LiddedBinBlock {
        private Single(Properties properties, double[][] closedBoxes, double[][] openBoxes) {
            super(properties, 1, 1, closedBoxes, openBoxes);
        }

        @Override
        protected boolean hasCol() {
            return false;
        }
    }

    private static final class WallMounted extends Single {
        private WallMounted(Properties properties, double[] box) {
            super(properties, new double[][]{box}, new double[][]{box});
        }

        @Override
        protected boolean needsSupport(int col) {
            return false;
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            Direction face = context.getClickedFace();
            if (!face.getAxis().isHorizontal()) return null;
            BlockState state = defaultBlockState().setValue(FACING, face);
            return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            Direction facing = state.getValue(FACING);
            BlockPos wall = pos.relative(facing.getOpposite());
            return level.getBlockState(wall).isFaceSturdy(level, wall, facing, SupportType.CENTER);
        }

        @Override
        protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction direction,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
            if (direction == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos)) {
                return Blocks.AIR.defaultBlockState();
            }
            return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
        }
    }
}
