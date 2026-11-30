package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

public final class UsableFurnitureBlock {
    public record Seat(double height, double depth, double lateral) {
        public Seat(double height, double depth) {
            this(height, depth, 0);
        }

        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player) {
            return FurnitureSeat.sit(level, pos, player, state.getValue(FacingBlock.FACING), height, depth, lateral);
        }
    }

    public static Seat seat(String id) {
        return switch (id) {
            case "dining_chair" -> new Seat(.58, .40);
            case "school_student_chair" -> new Seat(.51, .38);
            case "park_bench_straight" -> new Seat(.49, .45);
            case "park_bench_end_left" -> new Seat(.49, .45, -.12);
            case "park_bench_end_right" -> new Seat(.49, .45, .12);
            case "clinic_waiting_chair" -> new Seat(.46, .39);
            case "restaurant_booth" -> new Seat(.56, .42);
            case "sofa", "sofa_leather" -> new Seat(.54, .34);
            case "armchair" -> new Seat(.5, .36);
            case "folding_chair" -> new Seat(.5, .4);
            case "office_chair" -> new Seat(.55, .4);
            case "bar_stool" -> new Seat(.84, .5);
            case "round_stool" -> new Seat(.7, .5);
            case "zabuton" -> new Seat(.13, .5);
            case "indoor_bench", "genkan_bench" -> new Seat(.5, .5);
            case "park_bench_backless" -> new Seat(.48, .5);
            case "park_bench_backless_end_left" -> new Seat(.48, .5, -.12);
            case "park_bench_backless_end_right" -> new Seat(.48, .5, .12);
            default -> null;
        };
    }

    public static String control(String id) {
        return switch (id) {
            case "kitchen_stove" -> "gas";
            case "kitchen_sink", "shower_fixture", "bathroom_vanity" -> "water";
            case "toilet" -> "flush";
            case "washing_machine" -> "wash";
            case "air_conditioner_outdoor", "refrigerator" -> "power";
            case "fan_desk" -> "fan";
            default -> null;
        };
    }

    public static InteractionResult toggle(Level level, BlockPos pos, String control, Runnable update) {
        if (level instanceof ServerLevel) {
            update.run();
            var sound = switch (control) {
                case "gas" -> SoundEvents.FLINTANDSTEEL_USE;
                case "water" -> SoundEvents.BUCKET_EMPTY;
                case "flush" -> SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE;
                default -> SoundEvents.LEVER_CLICK;
            };
            level.playSound(null, pos, sound, SoundSource.BLOCKS, .4f, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static final class Single extends FacingBlock {
        private final Seat seat;

        public Single(Properties properties, Seat seat, double[]... boxes) {
            super(properties, boxes);
            this.seat = seat;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            return seat.use(state, level, pos, player);
        }
    }

    public static final class Line extends ConnBlock {
        private final Seat seat;
        private final boolean unclipped;

        public Line(Properties properties, Seat seat, double[]... boxes) {
            this(properties, seat, boxes, false);
        }

        public Line(Properties properties, Seat seat, double[][] boxes, boolean unclipped) {
            super(properties, boxes);
            this.seat = seat;
            this.unclipped = unclipped;
        }

        @Override
        protected net.minecraft.world.phys.shapes.VoxelShape computeShape(BlockState state) {
            return unclipped ? Shape.unclipped(boxes(state), state.getValue(FACING)) : super.computeShape(state);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            return seat.use(state, level, pos, player);
        }
    }

    public static final class Corner extends com.l1ght.samidare.block.konbini.CounterBlock {
        private final Seat seat;

        public Corner(Properties properties, Seat seat, double[]... boxes) {
            super(properties, boxes);
            this.seat = seat;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            return seat.use(state, level, pos, player);
        }
    }

    public static class Appliance extends FacingBlock {
        private final String control;

        public Appliance(Properties properties, String control, double[]... boxes) {
            super(properties, boxes);
            this.control = control;
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, false).setValue(BlockStateProperties.OPEN, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(BlockStateProperties.LIT);
            builder.add(BlockStateProperties.OPEN);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (control.equals("gas") && hit.getDirection() == net.minecraft.core.Direction.UP && !player.getMainHandItem().isEmpty())
                return InteractionResult.PASS;
            if (control.equals("flush") && player.isShiftKeyDown()) {
                if (!level.isClientSide) {
                    level.setBlock(pos, state.cycle(BlockStateProperties.OPEN), UPDATE_ALL);
                    level.playSound(null, pos, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, .4f, 1.4f);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (control.equals("flush") && state.getValue(BlockStateProperties.LIT)) return InteractionResult.sidedSuccess(level.isClientSide);
            if (control.equals("flush")) return toggle(level, pos, control, () -> {
                level.setBlock(pos, state.setValue(BlockStateProperties.LIT, true), UPDATE_ALL);
                level.scheduleTick(pos, this, 25);
            });
            return toggle(level, pos, control, () -> {
                level.setBlock(pos, state.cycle(BlockStateProperties.OPEN).setValue(BlockStateProperties.LIT,
                        !state.getValue(BlockStateProperties.LIT)), UPDATE_ALL);
                if (control.equals("flush")) level.scheduleTick(pos, this, 25);
            });
        }

        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
            if (state.getValue(BlockStateProperties.LIT)) {
                level.setBlock(pos, state.setValue(BlockStateProperties.LIT, false), UPDATE_ALL);
            }
        }
    }

    public static class TallAppliance extends ExportedMultiBlock {
        private final String control;

        public TallAppliance(Properties properties, String control, java.util.function.IntFunction<double[][]> outlines) {
            super(properties, 1, 2, outlines);
            this.control = control;
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, false).setValue(BlockStateProperties.OPEN, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(BlockStateProperties.LIT);
            builder.add(BlockStateProperties.OPEN);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            return toggle(level, pos, control, () -> setAll(level, state, pos,
                    part -> part.setValue(BlockStateProperties.LIT, !state.getValue(BlockStateProperties.LIT))
                            .setValue(BlockStateProperties.OPEN, !state.getValue(BlockStateProperties.OPEN))));
        }
    }

    private UsableFurnitureBlock() {}
}
