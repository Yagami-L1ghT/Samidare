package com.l1ght.samidare.block;

import com.l1ght.samidare.block.konbini.CounterBlock;
import com.l1ght.samidare.registry.ExportedBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;

public final class ApplianceBlocks {
    public static Block create(ExportedBlocks.Asset asset, Properties properties) {
        return switch (asset.id()) {
            case "fan_wall", "fan_floor" -> new Rotating(properties, false, asset.boxes());
            case "washing_machine" -> new Rotating(properties, true, asset.boxes());
            case "refrigerator" -> new Refrigerator(properties);
            case "kitchen_base_cabinet" -> new DrawerCounter(properties, asset.boxes());
            case "kitchen_sink", "kitchen_sink_double" ->
                    new KitchenSink(properties, asset.id().endsWith("_double") ? 8 : 11.77);
            case "bathroom_vanity" -> new Vanity(properties);
            case "toilet", "toilet_plain", "toilet_wall" -> new Toilet(properties, asset.id());
            default -> null;
        };
    }

    private static final class KitchenSink extends UsableFurnitureBlock.Appliance implements BasinWater.Fixture {
        private final BasinWater.Basin basin;
        private final double faucetX;

        KitchenSink(Properties properties, double x) {
            super(properties, "water", Shape.b(0, 0, 1.21, 16, 15.70, 16),
                    Shape.b(0, 15.70, 15.32, 16, 16, 16),
                    Shape.b(x-1.04, 15.70, 13.22, x+1.43, 20.99, 15.15),
                    Shape.b(x-.49, 19.93, 9.39, x+.49, 21.06, 13.22));
            basin = x == 8 ? BasinWater.Basin.DOUBLE_SINK : BasinWater.Basin.SINGLE_SINK;
            faucetX = x;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            var front = state.getValue(FACING);
            var offset = hit.getLocation().subtract(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
            var right = front.getClockWise();
            double x = 8 + 16 * (offset.x * right.getStepX() + offset.z * right.getStepZ());
            double z = 8 - 16 * (offset.x * front.getStepX() + offset.z * front.getStepZ());
            if (offset.y < .91 || Math.abs(x - faucetX) > 2.1 || z < 8.85 || z > 15.6) return InteractionResult.PASS;
            return super.useWithoutItem(state, level, pos, player, hit);
        }

        @Override
        protected FluidState getFluidState(BlockState state) {
            return state.getValue(LIT) ? BasinWater.state(basin, state.getValue(FACING)) : super.getFluidState(state);
        }

        @Override
        protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
            // The inset surface does not waterlog the whole cabinet cell.
            return true;
        }

        @Override
        protected VoxelShape computeShape(BlockState state) {
            return Shape.unclipped(boxes, state.getValue(FACING));
        }
    }

    private static final class Vanity extends UsableFurnitureBlock.TallAppliance implements BasinWater.Fixture {
        Vanity(Properties properties) {
            super(properties, "water", row -> row == 0
                    ? new double[][]{Shape.b(0, 0, 2.17, 16, 14.6, 16),
                    Shape.b(.16, 14.6, 15.35, 15.84, 16, 16), Shape.b(7.25, 14.6, 13.33, 8.97, 16, 14.91)}
                    : new double[][]{Shape.b(.26, 3.63, 11.24, 15.74, 15.82, 16),
                    Shape.b(.16, 0, 15.35, 15.84, 3.63, 16), Shape.b(7.67, 0, 10.96, 8.34, 2.2, 14.39)});
        }

        @Override
        protected FluidState getFluidState(BlockState state) {
            if (rowOf(state) == 0 && state.getValue(LIT)) {
                return BasinWater.state(BasinWater.Basin.VANITY, state.getValue(FACING));
            }
            return super.getFluidState(state);
        }
    }

    private static final class Toilet extends UsableFurnitureBlock.Appliance implements BasinWater.Fixture {
        private static final double[] LID = Shape.b(4.20, 8.20, 9.52, 11.80, 16.14, 10.26);
        private static final double[] SEAT = Shape.b(3.94, 5.15, 1.80, 12.06, 8.51, 11.84);
        private static final double[][] PEDESTAL = {
                SEAT, Shape.b(4.55, 0, 3.85, 11.45, 5.15, 13.29), Shape.b(3.91, 7.64, 11.71, 12.60, 15.79, 16)
        };
        private static final double[][] WALL = {
                SEAT, Shape.b(4.55, 4.46, 2.65, 11.45, 5.15, 14.89), Shape.b(3.07, 0, 14.59, 12.93, 16, 16)
        };

        Toilet(Properties properties, String id) {
            super(properties, "flush", id.equals("toilet_wall") ? WALL : PEDESTAL);
        }

        @Override
        protected FluidState getFluidState(BlockState state) {
            return state.getValue(OPEN) ? BasinWater.state(BasinWater.Basin.TOILET, state.getValue(FACING)) : super.getFluidState(state);
        }

        @Override
        protected VoxelShape computeShape(BlockState state) {
            if (!state.getValue(OPEN)) return super.computeShape(state);
            double[][] pieces = java.util.Arrays.copyOf(boxes, boxes.length + 1);
            pieces[boxes.length] = LID;
            return Shape.unclipped(pieces, state.getValue(FACING));
        }
    }

    private static final class Rotating extends UsableFurnitureBlock.Appliance implements EntityBlock {
        private final boolean washer;

        Rotating(Properties properties, boolean washer, double[][] boxes) {
            super(properties, washer ? "wash" : "fan", boxes);
            this.washer = washer;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new FanBlock.RotorEntity(pos, state);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide && level.getBlockEntity(pos) == null) level.setBlockEntity(newBlockEntity(pos, state));
            if (!washer) return super.useWithoutItem(state, level, pos, player, hit);
            boolean open = state.getValue(OPEN);
            if (!operatingFace(state, hit, open)) return InteractionResult.PASS;
            if (player.isShiftKeyDown() && open) return InteractionResult.sidedSuccess(level.isClientSide);
            return UsableFurnitureBlock.toggle(level, pos, "wash", () -> {
                BlockState next = player.isShiftKeyDown() ? state.cycle(LIT)
                        : state.setValue(OPEN, !open).setValue(LIT, false);
                level.setBlock(pos, next, UPDATE_ALL);
            });
        }

        @Override
        protected VoxelShape computeShape(BlockState state) {
            if (!washer) return super.computeShape(state);
            var body = Shape.b(.36, 0, 1.94, 15.64, 16, 16);
            var door = state.getValue(OPEN) ? Shape.b(1.87, 2.55, -8.57, 3.34, 11.75, 1.73)
                    : Shape.b(2.70, 2.55, .40, 13.15, 11.75, 1.94);
            return Shape.unclipped(new double[][]{body, door}, state.getValue(FACING));
        }
    }

    private static final class Refrigerator extends ExportedMultiBlock {
        Refrigerator(Properties properties) {
            super(properties, 1, 2, row -> new double[0][]);
            registerDefaultState(defaultBlockState().setValue(LIT, false).setValue(OPEN, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(LIT, OPEN);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!operatingFace(state, hit, state.getValue(OPEN))) return InteractionResult.PASS;
            BlockPos anchor = anchorPos(state, pos);
            if (!isComplete(level, state, anchor)) return InteractionResult.FAIL;
            return UsableFurnitureBlock.toggle(level, pos, "power", () -> {
                if (player.isShiftKeyDown()) {
                    boolean lit = !level.getBlockState(anchor).getValue(LIT);
                    setAll(level, state, pos, part -> part.setValue(LIT, lit));
                } else {
                    level.setBlock(pos, state.cycle(OPEN), UPDATE_ALL);
                }
            });
        }

        @Override
        protected double[][] boxes(BlockState state) {
            var body = Shape.b(.33, 0, 2.72, 15.67, 16, 16);
            if (!state.getValue(OPEN)) return new double[][]{body, Shape.b(.39, .12, .91, 15.61, 15.74, 2.84)};
            var door = Shape.b(-.97, .12, -12.12, 1.22, 15.74, 3.18);
            if (rowOf(state) == 0) return new double[][]{body, door, Shape.b(.87, 5.18, -10.31, 2.43, 6.66, 1.47)};
            return new double[][]{body, door, Shape.b(.87, 1.25, -10.76, 3.92, 2.73, 1.65),
                    Shape.b(.87, 7.53, -10.76, 3.54, 9.01, 1.65), Shape.b(.87, 11.12, -10.76, 3.02, 12.60, 1.65)};
        }
    }

    private static final class DrawerCounter extends CounterBlock {
        DrawerCounter(Properties properties, double[][] boxes) {
            super(properties, boxes);
            registerDefaultState(defaultBlockState().setValue(OPEN, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(OPEN);
        }

        @Override
        protected Props.Conn compute(net.minecraft.world.level.BlockGetter level, BlockPos pos, net.minecraft.core.Direction facing) {
            Props.Conn shape = super.compute(level, pos, facing);
            if (!shape.linear()) return shape;
            return Props.Conn.of(shape == Props.Conn.RIGHT || shape == Props.Conn.MIDDLE
                            || kitchenMate(level.getBlockState(pos.relative(facing.getClockWise())), facing),
                    shape == Props.Conn.LEFT || shape == Props.Conn.MIDDLE
                            || kitchenMate(level.getBlockState(pos.relative(facing.getCounterClockWise())), facing));
        }

        private static boolean kitchenMate(BlockState state, net.minecraft.core.Direction facing) {
            var blocks = com.l1ght.samidare.registry.SamidareContent.BLOCKS_BY_ID;
            return (state.getBlock() instanceof KitchenSink || state.is(blocks.get("kitchen_stove").get()))
                    && state.getValue(FACING) == facing;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!operatingFace(state.setValue(FACING, modelFacing(state)), hit, state.getValue(OPEN))) return InteractionResult.PASS;
            var shape = state.getValue(conn());
            if (!shape.linear() && !shape.outer() && !state.getValue(OPEN)) return InteractionResult.PASS;
            return UsableFurnitureBlock.toggle(level, pos, "drawer",
                    () -> level.setBlock(pos, state.cycle(OPEN), UPDATE_ALL));
        }

        @Override
        protected VoxelShape computeShape(BlockState state) {
            var shape = state.getValue(conn());
            double end = shape.outer() ? 14.34 : 16;
            var body = Shape.b(0, 0, 1.25, end, 16, 16);
            var returnLeg = Shape.b(13.1, 0, 0, 16, 14.64, 1.25);
            var returnWorktop = Shape.b(14.49, 14.64, 0, 16, 16, 1.25);
            var drawer = Shape.b(.09, 10.37, -1.32, end-.09, 14.02, 1.25);
            double[][] bounds = !shape.linear() && !shape.outer() ? new double[][]{body, returnLeg, returnWorktop}
                    : state.getValue(OPEN) ? new double[][]{body, drawer} : new double[][]{body};
            return Shape.unclipped(bounds, modelFacing(state));
        }
    }

    private static boolean operatingFace(BlockState state, BlockHitResult hit, boolean open) {
        var front = state.getValue(FacingBlock.FACING);
        var side = hit.getDirection();
        return side == front || open && side.getAxis().isHorizontal() && side != front.getOpposite();
    }

    private ApplianceBlocks() {}
}
