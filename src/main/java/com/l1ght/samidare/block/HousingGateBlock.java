package com.l1ght.samidare.block;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import static com.l1ght.samidare.block.Shape.b;

/** The local collision volumes for the housing cabinets, hatches and sliding panels. */
public class HousingGateBlock extends ExportedMultiBlock.Gate {
    private final double[][][] closed;
    private final double[][][] open;

    public HousingGateBlock(Properties properties, String id, int height) {
        super(properties, 1, height, true, false);
        if (id.equals("fusuma") || id.equals("oshiire")) woodenSound();
        closed = localRows(assembly(id, false, height), height);
        open = localRows(assembly(id, true, height), height);
    }

    @Override
    protected double[][] boxes(BlockState state) {
        var rows = state.getValue(BlockStateProperties.OPEN) ? open : closed;
        return rows[Math.min(rows.length - 1, MultiBlock.rowOf(state))];
    }

    private static double[][] assembly(String id, boolean open, int height) {
        if (id.equals("elevator_door") || id.equals("elevator_cabin")) {
            var portal = new double[][]{
                b(0, 0, 0, open ? 2.27 : 1.27, 30.54, 2.42),
                b(open ? 13.73 : 14.73, 0, 0, 16, 30.54, 2.42),
                open ? b(1.26, 0, 0, 14.74, .47, 3.07) : b(1.26, 0, 1.41, 14.74, 29.7, 2.42),
                b(0, 29.7, 0, 16, 32, 2.42)
            };
            if (id.equals("elevator_door")) return portal;
            var cabin = Arrays.copyOf(portal, 9);
            cabin[4] = b(.68, 30.27, 2.42, 15.32, 31.35, 16);
            cabin[5] = b(.68, .47, 2.42, 1.27, 30.54, 15.42);
            cabin[6] = b(14.73, .47, 2.42, 15.32, 30.54, 15.42);
            cabin[7] = b(.78, 0, 15.42, 15.22, 30.54, 16);
            cabin[8] = b(1.27, 0, 2.42, 14.73, .47, 15.42);
            return cabin;
        }
        if (id.equals("fusuma")) return open ? new double[][]{
                b(0, 0, 6.6, 16, .54, 9.4), b(0, 30.66, 6.6, 16, 32, 9.4),
                b(0, .40, 6.6, .41, 30.80, 9.4), b(15.59, .40, 6.6, 16, 30.80, 9.4),
                b(10.95, .40, 6.99, 18.83, 30.80, 7.84), b(10.95, .40, 8.16, 18.83, 30.80, 9.01)
        } : new double[][]{b(0, 0, 6.6, 16, 32, 9.4)};
        if (!open) return new double[][]{b(0, 0, 0, 16, height * 16, 16)};
        return switch (id) {
            case "oshiire" -> new double[][]{
                    b(0, 0, .38, 16, .56, 16), b(0, 30.96, .38, 16, 32, 16),
                    b(0, .56, 2.4, .65, 30.96, 15.26), b(15.35, .56, .38, 16, 30.96, 15.26),
                    b(0, .56, 15.26, 16, 30.96, 16), b(0, .56, .38, 8.26, 30.96, 2.4),
                    b(.65, 14.25, 2.53, 15.35, 15.1, 15.26),
                    b(2.4, 15.1, 5.96, 14.3, 20.31, 14.26), b(9.12, .56, 4.96, 14.79, 9.96, 14.72)
            };
            case "pipe_shaft_door" -> new double[][]{
                    b(0, 0, 0, 16, .61, 16), b(0, 31.18, 0, 16, 32, 16),
                    b(0, .61, 0, .79, 31.18, 15.33), b(15.21, .61, 0, 16, 31.18, 15.33),
                    b(0, .61, 15.33, 16, 31.18, 16), b(3.45, .61, 10.7, 13.45, 31.18, 15.33),
                    b(14.31, .65, -13.31, 15.97, 31.18, .89)
            };
            case "balcony_escape_hatch" -> new double[][]{
                    b(0, 0, 0, 16, 16, 2.1), b(0, 0, 13.9, 16, 16, 16),
                    b(0, 0, 2.1, 2.1, 16, 13.9), b(13.9, 0, 2.1, 16, 16, 13.9),
                    b(2.62, 15.7, 12.9, 13.38, 26.46, 13.69)
            };
            case "water_meter_box" -> new double[][]{
                    b(0, 0, 0, 16, 8.95, 16), b(0, 8.95, 0, 16, 16, 3), b(0, 8.95, 13, 16, 16, 16),
                    b(0, 8.95, 3, 3, 16, 13), b(13, 8.95, 3, 16, 16, 13),
                    b(3.36, 15.7, 12.16, 12.64, 24.98, 12.95)
            };
            case "garbage_station" -> new double[][]{
                    b(0, 0, 0, 16, .53, 16), b(0, 14.94, 0, 16, 16, 16),
                    b(0, .53, 0, 1, 14.94, 16), b(15, .53, 0, 16, 14.94, 16),
                    b(1, .53, 15, 15, 14.94, 16), b(1, 12.32, .11, 15, 14.94, 1),
                    b(.64, 1.23, -6.09, 1.53, 12.32, .87), b(14.47, 1.23, -6.09, 15.36, 12.32, .87)
            };
            default -> throw new IllegalArgumentException("No housing gate model for " + id);
        };
    }

    private static double[][][] localRows(double[][] boxes, int height) {
        if (height == 1) return new double[][][]{boxes};
        double[][][] result = new double[height][][];
        for (int row = 0; row < height; row++) {
            result[row] = Shape.inRow(boxes, row);
        }
        return result;
    }

    public static final class GarbageStation extends HousingGateBlock {
        // A missing flag in an existing world keeps the original filled appearance.
        public static final BooleanProperty OPEN_EMPTY = BooleanProperty.create("open_empty");
        private final double[][] openFilled;

        public GarbageStation(Properties properties) {
            super(properties, "garbage_station", 1);
            registerDefaultState(defaultBlockState().setValue(OPEN_EMPTY, false));
            var shell = super.boxes(defaultBlockState().setValue(BlockStateProperties.OPEN, true));
            openFilled = Arrays.copyOf(shell, shell.length + 1);
            openFilled[shell.length] = b(2.1, .53, 7.8, 14.64, 7.4, 14.1);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(OPEN_EMPTY);
        }

        @Override
        protected double[][] boxes(BlockState state) {
            return state.getValue(BlockStateProperties.OPEN) && !state.getValue(OPEN_EMPTY) ? openFilled : super.boxes(state);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
            if (!level.isClientSide()) {
                boolean open = state.getValue(BlockStateProperties.OPEN);
                boolean nextOpen = !open || state.getValue(OPEN_EMPTY);
                setAll(level, state, pos, member -> member.setValue(BlockStateProperties.OPEN, nextOpen).setValue(OPEN_EMPTY, !open));
                if (nextOpen != open) {
                    level.playSound(null, pos, nextOpen ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
                            SoundSource.BLOCKS, .6f, 1);
                }
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
    }
}
